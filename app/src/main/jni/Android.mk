LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := teamspeakmodern_echo
LOCAL_C_INCLUDES := $(LOCAL_PATH)/speexdsp/include
LOCAL_CFLAGS := -O2 -fvisibility=hidden -DFLOATING_POINT -DUSE_SMALLFT -DEXPORT=
LOCAL_SRC_FILES := echo.c echo_jni.c \
    speexdsp/libspeexdsp/mdf.c \
    speexdsp/libspeexdsp/preprocess.c \
    speexdsp/libspeexdsp/filterbank.c \
    speexdsp/libspeexdsp/fftwrap.c \
    speexdsp/libspeexdsp/smallft.c \
    speexdsp/libspeexdsp/resample.c
LOCAL_LDLIBS := -lm
include $(BUILD_SHARED_LIBRARY)
