#include <jni.h>
#include <stdlib.h>

#include "echo.h"

typedef struct {
    Echo *echo;
    jshort *render;
    jshort *capture;
} Session;

static void destroy(Session *session) {
    if (!session) return;
    echo_destroy(session->echo);
    free(session->render);
    free(session->capture);
    free(session);
}

JNIEXPORT jlong JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeCreate(
        JNIEnv *env, jclass cls, jint capture_rate, jint render_rate) {
    if (capture_rate < 4000 || render_rate < 4000) return 0;
    Session *session = calloc(1, sizeof(*session));
    if (!session) return 0;
    session->echo = echo_create(capture_rate, render_rate);
    if (session->echo) {
        session->render = calloc(echo_render_capacity(session->echo), sizeof(jshort));
        session->capture = calloc(echo_capture_capacity(session->echo), sizeof(jshort));
    }
    if (!session->render || !session->capture) {
        destroy(session);
        return 0;
    }
    return (jlong)(intptr_t)session;
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeDestroy(
        JNIEnv *env, jclass cls, jlong ptr) {
    destroy((Session *)(intptr_t)ptr);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeRender(
        JNIEnv *env, jclass cls, jlong ptr, jshortArray pcm, jlong timestamp) {
    Session *session = (Session *)(intptr_t)ptr;
    if (!pcm) {
        echo_render(session->echo, NULL, 0, timestamp);
        return;
    }
    int count = (*env)->GetArrayLength(env, pcm);
    int capacity = echo_render_capacity(session->echo);
    if (count > capacity) count = capacity;
    (*env)->GetShortArrayRegion(env, pcm, 0, count, session->render);
    echo_render(session->echo, session->render, count, timestamp);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeCapture(
        JNIEnv *env, jclass cls, jlong ptr, jshortArray pcm, jint count, jlong timestamp) {
    Session *session = (Session *)(intptr_t)ptr;
    if (!pcm || count <= 0 || count > (*env)->GetArrayLength(env, pcm)
            || count > echo_capture_capacity(session->echo)) {
        return;
    }
    (*env)->GetShortArrayRegion(env, pcm, 0, count, session->capture);
    echo_capture(session->echo, session->capture, count, timestamp);
    (*env)->SetShortArrayRegion(env, pcm, 0, count, session->capture);
}

JNIEXPORT void JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeStartMeasurement(
        JNIEnv *env, jclass cls, jlong ptr) {
    Session *session = (Session *)(intptr_t)ptr;
    echo_start_measurement(session->echo);
}

JNIEXPORT jlongArray JNICALL Java_dev_aya_teamspeakmodern_SoftwareEcho_nativeFinishMeasurement(
        JNIEnv *env, jclass cls, jlong ptr) {
    Session *session = (Session *)(intptr_t)ptr;
    EchoMeasurement measurement;
    if (!echo_finish_measurement(session->echo, &measurement)) return NULL;
    jlong values[] = {
        measurement.playback_blocks, measurement.capture_blocks, measurement.processed_blocks,
        measurement.input_energy, measurement.output_energy, measurement.delay_ms
    };
    jlongArray result = (*env)->NewLongArray(env, 6);
    if (result) (*env)->SetLongArrayRegion(env, result, 0, 6, values);
    return result;
}
