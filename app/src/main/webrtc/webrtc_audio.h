#pragma once

#include <cstddef>
#include <cstdint>

extern "C" {

struct WebRtcSession;

struct WebRtcMeasurement {
    int64_t playback_blocks;
    int64_t capture_blocks;
    int64_t processed_blocks;
    int64_t input_energy;
    int64_t output_energy;
    int64_t delay_ms;
};

WebRtcSession* tsm_apm_create(int capture_rate, int render_rate, bool echo, int noise_level);
void tsm_apm_destroy(WebRtcSession* session);
void tsm_apm_noise_level(WebRtcSession* session, int level);
int tsm_apm_input_capacity(const WebRtcSession* session);
int tsm_apm_render_capacity(const WebRtcSession* session);
void tsm_apm_render(WebRtcSession* session, const int16_t* pcm, int count, int64_t ns);
void tsm_apm_capture(WebRtcSession* session, int16_t* pcm, int count, int64_t ns);
void tsm_apm_measure_start(WebRtcSession* session);
bool tsm_apm_measure_end(WebRtcSession* session, WebRtcMeasurement* result);

}
