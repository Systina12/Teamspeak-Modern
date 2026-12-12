// Link this test with app/src/main/webrtc/webrtc_audio.cc and WebRTC APM 2.1.
// It exercises the production stream API, not a model of its filter state.
#include "webrtc_audio.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <vector>

enum class Boundary { Continuous, PlaybackStop, CaptureStop, Gap, NewLevel };

static std::vector<int16_t> segment(int rate, bool echo, bool gain, int noise, Boundary event) {
    auto* session = tsm_apm_create(rate, rate, echo, noise, gain);
    if (!session) std::abort();
    const int count = tsm_apm_input_capacity(session);
    std::vector<int16_t> block(count);
    for (int i = 0; i < count; ++i)
        block[i] = static_cast<int16_t>(14000 * std::sin(2 * 3.14159265 * 500 * i / rate));
    constexpr int64_t start = 10000000000LL;
    tsm_apm_capture(session, block.data(), count, start);
    if (event == Boundary::CaptureStop) tsm_apm_capture(session, nullptr, 0, start + 10000000);
    if (event == Boundary::PlaybackStop) tsm_apm_render(session, nullptr, 0, start + 10000000);
    if (event == Boundary::NewLevel) tsm_apm_noise_level(session, 1);
    std::fill(block.begin(), block.end(), 0);
    const int64_t interval = event == Boundary::Gap ? 3000000000LL : 20000000LL;
    tsm_apm_capture(session, block.data(), count, start + interval);
    tsm_apm_destroy(session);
    return block;
}

int main() {
    int errors = 0;
    for (int rate : {8000, 16000, 22050, 32000, 44100, 48000}) {
        for (int config : {1, 2, 3, 4, 5, 6, 7}) {
            const auto run = [&](Boundary event) {
                return segment(rate, config & 1, config & 2, config & 4 ? 2 : -1, event);
            };
            auto continuous = run(Boundary::Continuous);
            if (run(Boundary::PlaybackStop) != continuous) {
                std::fprintf(stderr, "%d/%d: playback reset microphone\n", rate, config);
                ++errors;
            }
            for (Boundary event : {Boundary::CaptureStop, Boundary::Gap, Boundary::NewLevel}) {
                if (event == Boundary::NewLevel && !(config & 4)) continue;
                auto result = run(event);
                if (std::any_of(result.begin(), result.end(), [](int x) { return x != 0; })) {
                    std::fprintf(stderr, "%d/%d: stale samples at boundary %d\n", rate, config, int(event));
                    ++errors;
                }
            }
        }
    }
    return errors == 0 ? 0 : 1;
}
