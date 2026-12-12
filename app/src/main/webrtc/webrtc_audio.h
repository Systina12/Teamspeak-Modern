#pragma once

#include <cstddef>
#include <cstdint>

extern "C" {

struct WebRtcSession;

WebRtcSession* tsm_apm_create(int capture_rate, int render_rate, bool echo, int noise_level, bool agc = false);
void tsm_apm_destroy(WebRtcSession* session);
void tsm_apm_noise_level(WebRtcSession* session, int level);
int tsm_apm_input_capacity(const WebRtcSession* session);
int tsm_apm_render_capacity(const WebRtcSession* session);
void tsm_apm_render(WebRtcSession* session, const int16_t* pcm, int count, int64_t ns);
void tsm_apm_capture(WebRtcSession* session, int16_t* pcm, int count, int64_t ns);

}
