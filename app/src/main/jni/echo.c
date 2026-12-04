#include "echo.h"

#include <math.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>

#include <speex/speex_echo.h>
#include <speex/speex_preprocess.h>
#include <speex/speex_resampler.h>

enum { TAIL_MS = 240, DELAY_LIMIT_MS = 550, DELAY_WINDOW_MS = 100, REFERENCE_MS = 1000 };

typedef struct {
    int64_t position;
    int16_t sample;
} ReferenceSample;

struct Echo {
    SpeexEchoState *filter;
    SpeexPreprocessState *suppressor;
    SpeexResamplerState *resampler;
    int capture_rate;
    int render_rate;
    int frame;
    int tail;
    int history_size;
    int64_t next_render;
    int64_t next_capture;
    int64_t last_render_signal;
    int64_t next_delay_check;
    int delay_samples;
    int reference_offset;
    int capture_history_count;
    int window_size;
    int delay_stride;
    int delay_bins;
    float previous_suppression;
    bool previous_had_reference;
    bool measuring;
    EchoMeasurement measurement;
    ReferenceSample *history;
    int16_t *capture_history;
    float *delay_reference;
    int16_t *resampled;
    int16_t *reference_frame;
    int16_t *output_frame;
    int16_t *previous_filtered;
    int16_t *previous_capture;
};

static int64_t sample_time(int64_t ns, int rate) {
    return (ns / 1000000000) * rate + (ns % 1000000000) * rate / 1000000000;
}

Echo *echo_create(int capture_rate, int render_rate) {
    Echo *echo = calloc(1, sizeof(*echo));
    if (!echo) return NULL;

    echo->capture_rate = capture_rate;
    echo->render_rate = render_rate;
    echo->frame = capture_rate / 100;
    echo->tail = capture_rate * TAIL_MS / 1000;
    echo->history_size = capture_rate * REFERENCE_MS / 1000;
    echo->filter = speex_echo_state_init(echo->frame, echo->tail);
    echo->suppressor = speex_preprocess_state_init(echo->frame, capture_rate);
    if (capture_rate != render_rate) {
        echo->resampler = speex_resampler_init(1, render_rate, capture_rate, 3, NULL);
    }
    echo->history = calloc(echo->history_size, sizeof(*echo->history));
    echo->delay_stride = (capture_rate + 2000) / 4000;
    echo->window_size = (capture_rate * DELAY_WINDOW_MS / 1000) / echo->delay_stride
            * echo->delay_stride;
    echo->delay_bins = (capture_rate * DELAY_LIMIT_MS / 1000) / echo->delay_stride;
    echo->capture_history = calloc(echo->window_size, sizeof(int16_t));
    echo->delay_reference = calloc(echo->delay_bins + echo->window_size / echo->delay_stride,
                                   sizeof(float));
    echo->resampled = calloc(echo->frame * 3, sizeof(int16_t));
    echo->reference_frame = calloc(echo->frame, sizeof(int16_t));
    echo->output_frame = calloc(echo->frame, sizeof(int16_t));
    echo->previous_filtered = calloc(echo->frame, sizeof(int16_t));
    echo->previous_capture = calloc(echo->frame, sizeof(int16_t));
    if (!echo->filter || !echo->suppressor || !echo->history || !echo->capture_history
            || !echo->delay_reference || !echo->resampled || !echo->reference_frame
            || !echo->output_frame || !echo->previous_filtered || !echo->previous_capture
            || (capture_rate != render_rate && !echo->resampler)) {
        echo_destroy(echo);
        return NULL;
    }
    speex_echo_ctl(echo->filter, SPEEX_ECHO_SET_SAMPLING_RATE, &echo->capture_rate);
    int noise_suppression = 0;
    int active_suppression = -5;
    speex_preprocess_ctl(echo->suppressor, SPEEX_PREPROCESS_SET_NOISE_SUPPRESS,
                         &noise_suppression);
    speex_preprocess_ctl(echo->suppressor, SPEEX_PREPROCESS_SET_ECHO_SUPPRESS_ACTIVE,
                         &active_suppression);
    speex_preprocess_ctl(echo->suppressor, SPEEX_PREPROCESS_SET_ECHO_STATE, echo->filter);
    echo->delay_samples = -1;
    return echo;
}

void echo_destroy(Echo *echo) {
    if (!echo) return;
    if (echo->suppressor) speex_preprocess_state_destroy(echo->suppressor);
    if (echo->filter) speex_echo_state_destroy(echo->filter);
    if (echo->resampler) speex_resampler_destroy(echo->resampler);
    free(echo->history);
    free(echo->capture_history);
    free(echo->delay_reference);
    free(echo->resampled);
    free(echo->reference_frame);
    free(echo->output_frame);
    free(echo->previous_filtered);
    free(echo->previous_capture);
    free(echo);
}

int echo_render_capacity(const Echo *echo) {
    return (echo->render_rate / 100) * 2;
}

int echo_capture_capacity(const Echo *echo) {
    return echo->frame * 2;
}

void echo_render(Echo *echo, const int16_t *pcm, int count, int64_t time_ns) {
    if (!pcm || count <= 0) {
        echo->next_render = 0;
        return;
    }

    // Timestamp the PCM when it is handed off to playback. Keep neighboring packets
    // contiguous so small changes in callback timing do not shift the filter.
    int64_t start = sample_time(time_ns, echo->capture_rate);
    if (echo->next_render && start <= echo->next_render + echo->frame * 3) {
        start = echo->next_render;
    } else if (echo->resampler) {
        speex_resampler_reset_mem(echo->resampler);
        speex_resampler_skip_zeros(echo->resampler);
    }
    if (echo->resampler) {
        spx_uint32_t input = (spx_uint32_t)count;
        spx_uint32_t output = (spx_uint32_t)(echo->frame * 3);
        if (speex_resampler_process_int(echo->resampler, 0, pcm, &input,
                                       echo->resampled, &output) != RESAMPLER_ERR_SUCCESS) {
            return;
        }
        pcm = echo->resampled;
        count = (int)output;
    }

    bool audible = false;
    for (int i = 0; i < count; i++) {
        int64_t position = start + i;
        ReferenceSample *sample = &echo->history[position % echo->history_size];
        sample->position = position + 1;
        sample->sample = pcm[i];
        if (pcm[i]) {
            echo->last_render_signal = position + 1;
            audible = true;
        }
    }
    if (echo->measuring && audible) echo->measurement.playback_blocks++;
    echo->next_render = start + count;
}

static int16_t reference_at(const Echo *echo, int64_t position) {
    if (position < 0) return 0;
    const ReferenceSample *sample = &echo->history[position % echo->history_size];
    return sample->position == position + 1 ? sample->sample : 0;
}

static void align_reference(Echo *echo, int64_t end) {
    int step = echo->delay_stride;
    int window = echo->window_size / step;
    int64_t start = end - echo->window_size;
    int64_t reference_start = start - echo->delay_bins * step;
    for (int i = 0; i < echo->delay_bins + window; i++) {
        int value = 0;
        for (int j = 0; j < step; j++) {
            value += reference_at(echo, reference_start + i * step + j);
        }
        echo->delay_reference[i] = (float)value / step;
    }
    // Downsample both sides for the delay search. The full-rate filter handles
    // the remaining alignment and the acoustic reflections.
    float mic[window];
    float mic_power = 0;
    for (int i = 0; i < window; i++) {
        int value = 0;
        for (int j = 0; j < step; j++) {
            value += echo->capture_history[(start + i * step + j) % echo->window_size];
        }
        mic[i] = (float)value / step;
        mic_power += mic[i] * mic[i];
    }
    if (mic_power < window * 64.f) return;

    float best = 0.50f;
    int best_delay = -1;
    for (int lag = 0; lag <= echo->delay_bins; lag++) {
        const float *ref = echo->delay_reference + echo->delay_bins - lag;
        float dot = 0;
        float ref_power = 0;
        for (int i = 0; i < window; i++) {
            dot += mic[i] * ref[i];
            ref_power += ref[i] * ref[i];
        }
        if (ref_power < window * 64.f) continue;
        float score = fabsf(dot) / sqrtf(ref_power * mic_power);
        if (score > best) {
            best = score;
            best_delay = lag * step;
        }
    }
    if (best_delay < 0) return;
    echo->delay_samples = best_delay;
    // Leave 60 ms for earlier reflections and ordinary timing drift.
    if (best_delay < echo->reference_offset + echo->frame * 2
            || best_delay > echo->reference_offset + echo->tail * 3 / 4) {
        int offset = best_delay - echo->frame * 6;
        if (offset < 0) offset = 0;
        if (offset != echo->reference_offset) {
            echo->reference_offset = offset;
            speex_echo_state_reset(echo->filter);
        }
    }
}

void echo_capture(Echo *echo, int16_t *pcm, int count, int64_t time_ns) {
    int64_t start = sample_time(time_ns, echo->capture_rate) - count;
    if (echo->next_capture && llabs(start - echo->next_capture) <= echo->frame * 3) {
        start = echo->next_capture;
    } else if (echo->next_capture) {
        speex_echo_state_reset(echo->filter);
        echo->capture_history_count = 0;
    }
    echo->next_capture = start + count;
    if (start < 0) return;

    for (int i = 0; i < count; i++) {
        echo->capture_history[(start + i) % echo->window_size] = pcm[i];
    }
    echo->capture_history_count += count;
    if (echo->capture_history_count > echo->window_size) {
        echo->capture_history_count = echo->window_size;
    }
    if (echo->capture_history_count == echo->window_size && start >= echo->next_delay_check
            && echo->last_render_signal && start - echo->last_render_signal <= echo->frame * 5) {
        align_reference(echo, start + count);
        echo->next_delay_check = start + echo->capture_rate / 4;
    }

    for (int offset = 0; offset + echo->frame <= count; offset += echo->frame) {
        int64_t position = start + offset - echo->reference_offset;
        bool has_reference = echo->last_render_signal
                && position - echo->last_render_signal <= echo->tail;
        if (has_reference) {
            for (int i = 0; i < echo->frame; i++) {
                echo->reference_frame[i] = reference_at(echo, position + i);
            }
            speex_echo_cancellation(echo->filter, pcm + offset, echo->reference_frame,
                                    echo->output_frame);
        } else {
            memcpy(echo->output_frame, pcm + offset, echo->frame * sizeof(int16_t));
        }
        float suppression = 0;
        if (has_reference) {
            float input_power = 1;
            float remaining_power = 0;
            for (int i = 0; i < echo->frame; i++) {
                int before = pcm[offset + i];
                int after = echo->output_frame[i];
                input_power += before * before;
                remaining_power += after * after;
            }
            // Use stronger suppression only when the adaptive filter removed
            // most of the input energy, indicating echo-dominated audio.
            suppression = fminf(1, fmaxf(0, (0.50f - remaining_power / input_power) / 0.40f));
        }
        memcpy(echo->reference_frame, echo->output_frame, echo->frame * sizeof(int16_t));
        // Overlap-add emits the preceding 10 ms. Keep that delay for the dry
        // microphone as well so the sample position does not change mid-call.
        speex_preprocess_run(echo->suppressor, echo->output_frame);
        if (echo->measuring) {
            echo->measurement.capture_blocks++;
            if (echo->previous_had_reference) {
                echo->measurement.processed_blocks++;
            }
        }
        for (int i = 0; i < echo->frame; i++) {
            int output = echo->previous_filtered[i] + (int)(echo->previous_suppression
                    * (echo->output_frame[i] - echo->previous_filtered[i]));
            if (echo->measuring && echo->previous_had_reference) {
                int before = echo->previous_capture[i];
                echo->measurement.input_energy += before * before;
                echo->measurement.output_energy += output * output;
            }
            echo->previous_capture[i] = pcm[offset + i];
            pcm[offset + i] = (int16_t)output;
            echo->previous_filtered[i] = echo->reference_frame[i];
        }
        echo->previous_suppression = suppression;
        echo->previous_had_reference = has_reference;
    }
}

void echo_start_measurement(Echo *echo) {
    echo->measurement = (EchoMeasurement){0};
    echo->measuring = true;
}

int echo_finish_measurement(Echo *echo, EchoMeasurement *measurement) {
    if (!echo->measuring) return 0;
    echo->measuring = false;
    *measurement = echo->measurement;
    measurement->delay_ms = echo->delay_samples < 0 ? -1
            : echo->delay_samples * 1000 / echo->capture_rate;
    return 1;
}
