#pragma once

#include <jni.h>

#include <atomic>
#include <memory>
#include <mutex>

#include "touchpad_backend.h"

namespace touchpad {

class TouchpadSession {
 public:
  TouchpadSession(JNIEnv* env, jobject sink, std::int64_t session_id);
  ~TouchpadSession();

  TouchpadSession(const TouchpadSession&) = delete;
  TouchpadSession& operator=(const TouchpadSession&) = delete;

  int Start();

  int Stop();

  [[nodiscard]] std::uint64_t Capabilities() const;

 private:
  void Emit(const EventFrame& frame);

  void EmitError(int code);

  JavaVM* jvm_ = nullptr;
  jobject sink_ = nullptr;
  jclass sink_class_ = nullptr;
  jmethodID event_method_ = nullptr;
  jmethodID error_method_ = nullptr;
  std::int64_t session_id_ = 0;
  std::unique_ptr<TouchpadBackend> backend_;
  std::atomic<bool> started_{false};
  std::atomic<std::int64_t> next_sequence_{0};
  std::mutex callback_mutex_;
};

}  // namespace touchpad

