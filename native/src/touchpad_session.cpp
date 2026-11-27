#include "touchpad_session.h"

#include <chrono>

#include "touchpad_bridge/touchpad_bridge.h"

namespace touchpad {
namespace {

std::int64_t MonotonicNanos() {
  return std::chrono::duration_cast<std::chrono::nanoseconds>(
             std::chrono::steady_clock::now().time_since_epoch())
      .count();
}

}  // namespace

TouchpadSession::TouchpadSession(JNIEnv* env, jobject sink, std::int64_t session_id)
    : sink_(env->NewGlobalRef(sink)),
      session_id_(session_id),
      backend_(CreateTouchpadBackend()) {
  env->GetJavaVM(&jvm_);
  sink_class_ = static_cast<jclass>(env->NewGlobalRef(env->GetObjectClass(sink)));
  event_method_ =
      env->GetMethodID(sink_class_, "onNativeEvent", "(JJIIDDJI)V");
  error_method_ = env->GetMethodID(sink_class_, "onNativeError", "(JI)V");
}

TouchpadSession::~TouchpadSession() {
  Stop();

  JNIEnv* env = nullptr;
  bool attached = false;
  if (jvm_ != nullptr) {
    const jint result = jvm_->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
    if (result == JNI_EDETACHED) {
      JavaVMAttachArgs args{
          .version = JNI_VERSION_1_8,
          .name = const_cast<char*>("touchpad-jni-cleanup"),
          .group = nullptr};
      attached = jvm_->AttachCurrentThreadAsDaemon(reinterpret_cast<void**>(&env), &args) == JNI_OK;
    } else if (result != JNI_OK) {
      env = nullptr;
    }
  }

  if (env != nullptr) {
    if (sink_ != nullptr) {
      env->DeleteGlobalRef(sink_);
      sink_ = nullptr;
    }
    if (sink_class_ != nullptr) {
      env->DeleteGlobalRef(sink_class_);
      sink_class_ = nullptr;
    }
  }
  if (attached && jvm_ != nullptr) {
    jvm_->DetachCurrentThread();
  }
}

int TouchpadSession::Start() {
  if (backend_ == nullptr || sink_ == nullptr || sink_class_ == nullptr || event_method_ == nullptr) {
    return TOUCHPAD_STATUS_INITIALIZATION_FAILED;
  }
  if (started_.exchange(true)) {
    return TOUCHPAD_STATUS_ALREADY_STARTED;
  }

  const int result = backend_->Start(
      [this](const EventFrame& frame) { Emit(frame); },
      [this](int code) { EmitError(code); });
  if (result != TOUCHPAD_STATUS_OK) {
    started_.store(false);
  }
  return result;
}

int TouchpadSession::Stop() {
  if (!started_.exchange(false)) {
    return TOUCHPAD_STATUS_OK;
  }
  if (backend_ != nullptr) {
    backend_->Stop();
  }
  return TOUCHPAD_STATUS_OK;
}

std::uint64_t TouchpadSession::Capabilities() const {
  return backend_ == nullptr ? TOUCHPAD_CAPABILITY_NONE : backend_->Capabilities();
}

void TouchpadSession::Emit(const EventFrame& frame) {
  if (!started_.load() || jvm_ == nullptr || sink_ == nullptr || event_method_ == nullptr) {
    return;
  }

  JNIEnv* env = nullptr;
  bool attached = false;
  const jint result = jvm_->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
  if (result == JNI_EDETACHED) {
    JavaVMAttachArgs args{
        .version = JNI_VERSION_1_8,
        .name = const_cast<char*>("touchpad-jni-callback"),
        .group = nullptr};
    attached = jvm_->AttachCurrentThreadAsDaemon(reinterpret_cast<void**>(&env), &args) == JNI_OK;
  } else if (result != JNI_OK) {
    return;
  }

  std::lock_guard lock(callback_mutex_);
  if (started_.load() && env != nullptr) {
    env->CallVoidMethod(
        sink_,
        event_method_,
        static_cast<jlong>(session_id_),
        static_cast<jlong>(next_sequence_.fetch_add(1)),
        static_cast<jint>(frame.event_type),
        static_cast<jint>(frame.finger_count),
        static_cast<jdouble>(frame.delta_x),
        static_cast<jdouble>(frame.delta_y),
        static_cast<jlong>(frame.timestamp_nanos > 0 ? frame.timestamp_nanos : MonotonicNanos()),
        static_cast<jint>(frame.source));
    if (env->ExceptionCheck()) {
      env->ExceptionClear();
    }
  }

  if (attached) {
    jvm_->DetachCurrentThread();
  }
}

void TouchpadSession::EmitError(int code) {
  if (!started_.load() || jvm_ == nullptr || sink_ == nullptr || error_method_ == nullptr) {
    return;
  }

  JNIEnv* env = nullptr;
  bool attached = false;
  const jint result = jvm_->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
  if (result == JNI_EDETACHED) {
    JavaVMAttachArgs args{
        .version = JNI_VERSION_1_8,
        .name = const_cast<char*>("touchpad-jni-error"),
        .group = nullptr};
    attached = jvm_->AttachCurrentThreadAsDaemon(reinterpret_cast<void**>(&env), &args) == JNI_OK;
  } else if (result != JNI_OK) {
    return;
  }

  std::lock_guard lock(callback_mutex_);
  if (started_.load() && env != nullptr) {
    env->CallVoidMethod(
        sink_,
        error_method_,
        static_cast<jlong>(session_id_),
        static_cast<jint>(code));
    if (env->ExceptionCheck()) {
      env->ExceptionClear();
    }
  }

  if (attached) {
    jvm_->DetachCurrentThread();
  }
}

}  // namespace touchpad

