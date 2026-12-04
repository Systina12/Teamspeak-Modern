#ifndef TEAMSPEAK_MODERN_ECHO_H
#define TEAMSPEAK_MODERN_ECHO_H

#include <stdint.h>

typedef struct Echo Echo;

typedef struct {
    int64_t playback_blocks;
    int64_t capture_blocks;
    int64_t processed_blocks;
    int64_t input_energy;
    int64_t output_energy;
    int64_t delay_ms;
} EchoMeasurement;

Echo *echo_create(int capture_rate, int render_rate);
void echo_destroy(Echo *echo);
void echo_render(Echo *echo, const int16_t *pcm, int count, int64_t time_ns);
void echo_capture(Echo *echo, int16_t *pcm, int count, int64_t time_ns);
int echo_render_capacity(const Echo *echo);
int echo_capture_capacity(const Echo *echo);
void echo_start_measurement(Echo *echo);
int echo_finish_measurement(Echo *echo, EchoMeasurement *measurement);

#endif
