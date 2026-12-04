#include "webrtc_audio.h"

#include <algorithm>
#include <cstdlib>
#include <memory>
#include <vector>

#include "api/audio/audio_processing.h"

namespace {

constexpr int64_t kNanosecondsPerSecond = 1000000000;
constexpr int kRenderLookbackFrames = 2;

struct ReferenceSample {
    int64_t time = -1;
    int16_t value = 0;
};

int64_t sample_index(int64_t ns, int rate) {
    return ns / kNanosecondsPerSecond * rate
         + ns % kNanosecondsPerSecond * rate / kNanosecondsPerSecond;
}

webrtc::AudioProcessing::Config config_for(bool echo, int level) {
    webrtc::AudioProcessing::Config config;
    config.echo_canceller.enabled = echo;
    config.echo_canceller.mobile_mode = false;
    config.noise_suppression.enabled = level >= 0;
    using Level = webrtc::AudioProcessing::Config::NoiseSuppression::Level;
    config.noise_suppression.level = static_cast<Level>(std::clamp(level, 0, 3));
    return config;
}

}  // namespace

struct WebRtcSession {
    WebRtcSession(int capture_rate, int render_rate, bool echo, int level)
        : capture(capture_rate, 1), render(render_rate, 1), echo_enabled(echo),
          history(echo ? render_rate : 0), playback(render.num_frames()),
          output(capture.num_frames()),
          processor(webrtc::AudioProcessingBuilder().SetConfig(config_for(echo, level)).Create()) {
        if (processor) {
            processor->Initialize({capture, capture, render, render});
        }
    }

    webrtc::StreamConfig capture;
    webrtc::StreamConfig render;
    const bool echo_enabled;
    std::vector<ReferenceSample> history;
    std::vector<int16_t> playback;
    std::vector<int16_t> output;
    rtc::scoped_refptr<webrtc::AudioProcessing> processor;
    int64_t next_render = -1;
    int64_t next_capture = -1;
    int64_t last_audible_render = -1;
    bool measuring = false;
    WebRtcMeasurement measurement{};
};

WebRtcSession* tsm_apm_create(int capture_rate, int render_rate, bool echo, int noise_level) {
    if (capture_rate < 8000 || render_rate < 8000 || (!echo && noise_level < 0)) {
        return nullptr;
    }
    auto session = std::make_unique<WebRtcSession>(capture_rate, render_rate, echo, noise_level);
    if (!session->processor) {
        return nullptr;
    }
    return session.release();
}

void tsm_apm_destroy(WebRtcSession* session) {
    delete session;
}

void tsm_apm_noise_level(WebRtcSession* session, int level) {
    session->processor->ApplyConfig(config_for(session->echo_enabled, level));
}

int tsm_apm_input_capacity(const WebRtcSession* session) {
    return static_cast<int>(session->capture.num_frames()) * 2;
}

int tsm_apm_render_capacity(const WebRtcSession* session) {
    return static_cast<int>(session->render.num_frames()) * 2;
}

void tsm_apm_render(WebRtcSession* session, const int16_t* pcm, int count, int64_t ns) {
    if (!session->echo_enabled) return;
    if (!pcm || count <= 0) {
        session->next_render = -1;
        return;
    }
    int64_t time = sample_index(ns, session->render.sample_rate_hz());
    if (session->next_render >= 0 &&
        time <= session->next_render + tsm_apm_render_capacity(session) * 3 / 2) {
        time = session->next_render;
    }
    bool audible = false;
    for (int i = 0; i < count; ++i) {
        int64_t position = time + i;
        session->history[position % session->history.size()] = {position, pcm[i]};
        if (pcm[i] != 0) {
            audible = true;
            session->last_audible_render = position;
        }
    }
    if (session->measuring && audible) ++session->measurement.playback_blocks;
    session->next_render = time + count;
}

void tsm_apm_capture(WebRtcSession* session, int16_t* pcm, int count, int64_t ns) {
    if (!pcm || count <= 0) return;
    const int capture_samples = static_cast<int>(session->capture.num_frames());
    const int render_samples = static_cast<int>(session->render.num_frames());
    int64_t position = sample_index(ns, session->render.sample_rate_hz()) -
                       (count / capture_samples + kRenderLookbackFrames) * render_samples;
    if (session->next_capture >= 0 && std::llabs(position - session->next_capture) <= 3 * render_samples) {
        position = session->next_capture;
    }

    for (int offset = 0; offset + capture_samples <= count; offset += capture_samples) {
        if (session->echo_enabled) {
            // Feed matching 10 ms blocks even when the playback thread is paused.
            for (int i = 0; i < render_samples; ++i) {
                int64_t index = position + i;
                const auto& reference = session->history[std::max<int64_t>(0, index) % session->history.size()];
                session->playback[i] = index >= 0 && reference.time == index ? reference.value : 0;
            }
            session->processor->ProcessReverseStream(session->playback.data(), session->render,
                                                     session->render, session->playback.data());
        }
        int16_t* input = pcm + offset;
        int status = session->processor->ProcessStream(input, session->capture, session->capture,
                                                       session->output.data());
        if (session->measuring) ++session->measurement.capture_blocks;
        if (status == webrtc::AudioProcessing::kNoError) {
            if (session->measuring && session->last_audible_render >= 0 &&
                position - session->last_audible_render < session->render.sample_rate_hz()) {
                ++session->measurement.processed_blocks;
                for (int i = 0; i < capture_samples; ++i) {
                    session->measurement.input_energy += input[i] * input[i];
                    session->measurement.output_energy += session->output[i] * session->output[i];
                }
            }
            std::copy_n(session->output.data(), capture_samples, input);
        }
        position += render_samples;
    }
    session->next_capture = position;
}

void tsm_apm_measure_start(WebRtcSession* session) {
    session->measurement = {};
    session->measuring = true;
}

bool tsm_apm_measure_end(WebRtcSession* session, WebRtcMeasurement* result) {
    if (!session->measuring) return false;
    session->measuring = false;
    *result = session->measurement;
    const auto delay = session->processor->GetStatistics().delay_ms;
    result->delay_ms = delay && *delay > 0 ? *delay + kRenderLookbackFrames * 10 : -1;
    return true;
}
