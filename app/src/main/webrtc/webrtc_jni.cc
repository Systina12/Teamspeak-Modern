#include <jni.h>

#include <algorithm>
#include <vector>

#include "webrtc_audio.h"

struct NativeSession {
    explicit NativeSession(WebRtcSession* audio)
        : audio(audio), playback(tsm_apm_render_capacity(audio)), capture(tsm_apm_input_capacity(audio)) {}
    ~NativeSession() { tsm_apm_destroy(audio); }

    WebRtcSession* audio;
    std::vector<int16_t> playback;
    std::vector<int16_t> capture;
};

extern "C" {

JNIEXPORT jlong JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeCreate(
        JNIEnv*, jclass, jint capture_rate, jint render_rate, jboolean echo, jint level) {
    auto* audio = tsm_apm_create(capture_rate, render_rate, echo, level);
    return audio ? reinterpret_cast<jlong>(new NativeSession(audio)) : 0;
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeDestroy(
        JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<NativeSession*>(handle);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeNoiseLevel(
        JNIEnv*, jclass, jlong handle, jint level) {
    tsm_apm_noise_level(reinterpret_cast<NativeSession*>(handle)->audio, level);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeRender(
        JNIEnv* env, jclass, jlong handle, jshortArray pcm, jlong timestamp) {
    auto* session = reinterpret_cast<NativeSession*>(handle);
    if (!pcm) {
        tsm_apm_render(session->audio, nullptr, 0, timestamp);
        return;
    }
    int count = std::min(env->GetArrayLength(pcm), static_cast<int>(session->playback.size()));
    env->GetShortArrayRegion(pcm, 0, count, session->playback.data());
    tsm_apm_render(session->audio, session->playback.data(), count, timestamp);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeCapture(
        JNIEnv* env, jclass, jlong handle, jshortArray pcm, jint count, jlong timestamp) {
    auto* session = reinterpret_cast<NativeSession*>(handle);
    if (!pcm || count <= 0 || count > env->GetArrayLength(pcm) ||
        count > static_cast<int>(session->capture.size())) {
        return;
    }
    env->GetShortArrayRegion(pcm, 0, count, session->capture.data());
    tsm_apm_capture(session->audio, session->capture.data(), count, timestamp);
    env->SetShortArrayRegion(pcm, 0, count, session->capture.data());
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeMeasureStart(
        JNIEnv*, jclass, jlong handle) {
    tsm_apm_measure_start(reinterpret_cast<NativeSession*>(handle)->audio);
}

JNIEXPORT jlongArray JNICALL Java_dev_aya_teamspeakmodern_WebRtcAudio_nativeMeasureEnd(
        JNIEnv* env, jclass, jlong handle) {
    WebRtcMeasurement stats;
    if (!tsm_apm_measure_end(reinterpret_cast<NativeSession*>(handle)->audio, &stats)) {
        return nullptr;
    }
    jlong values[] = {
        stats.playback_blocks, stats.capture_blocks, stats.processed_blocks,
        stats.input_energy, stats.output_energy, stats.delay_ms
    };
    jlongArray result = env->NewLongArray(6);
    if (result) env->SetLongArrayRegion(result, 0, 6, values);
    return result;
}

}
