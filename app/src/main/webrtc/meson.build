tsm_sources = files('webrtc_audio.cc')
if host_system == 'android'
  tsm_sources += files('webrtc_jni.cc')
endif
shared_library(
  'teamspeakmodern_webrtc',
  tsm_sources,
  dependencies: [audio_processing_dep] + os_deps,
  include_directories: webrtc_inc,
  cpp_args: common_cxxflags,
  link_args: ['-Wl,--exclude-libs,ALL'],
)
