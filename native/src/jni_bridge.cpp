#include <jni.h>

#include <atomic>
#include <cstdint>
#include <iterator>
#include <memory>
#include <mutex>
#include <unordered_map>

#include "touchpad_bridge/touchpad_bridge.h"
#include "touchpad_session.h"

namespace {

std::mutex g_sessions_mutex;
std::unordered_map<std::int64_t, std::shared_ptr<touchpad::TouchpadSession>> g_sessions;
std::atomic<std::int64_t> g_next_session_id{1};

std::shared_ptr<touchpad::TouchpadSession> FindSession(jlong session_id) {
  std::lock_guard lock(g_sessions_mutex);
  const auto found = g_sessions.find(static_cast<std::int64_t>(session_id));
  return found == g_sessions.end() ? nullptr : found->second;
}

jstring JNICALL NativeVersion(JNIEnv* env, jobject) {
  try {
    return env->NewStringUTF(TOUCHPAD_BRIDGE_VERSION);
  } catch (...) {
    return nullptr;
  }
}

jlong JNICALL CreateSession(JNIEnv* env, jobject, jobject sink) {
  try {
    const auto id = g_next_session_id.fetch_add(1);
    auto session = std::make_shared<touchpad::TouchpadSession>(env, sink, id);
    {
      std::lock_guard lock(g_sessions_mutex);
      g_sessions.emplace(id, std::move(session));
    }
    return static_cast<jlong>(id);
  } catch (...) {
    return 0;
  }
}

jint JNICALL StartSession(JNIEnv*, jobject, jlong session_id, jlong) {
  try {
    const auto session = FindSession(session_id);
    return session == nullptr ? TOUCHPAD_STATUS_INVALID_SESSION : session->Start();
  } catch (...) {
    return TOUCHPAD_STATUS_INITIALIZATION_FAILED;
  }
}

jint JNICALL StopSession(JNIEnv*, jobject, jlong session_id) {
  try {
    const auto session = FindSession(session_id);
    return session == nullptr ? TOUCHPAD_STATUS_INVALID_SESSION : session->Stop();
  } catch (...) {
    return TOUCHPAD_STATUS_INTERNAL_ERROR;
  }
}

void JNICALL DestroySession(JNIEnv*, jobject, jlong session_id) {
  try {
    std::shared_ptr<touchpad::TouchpadSession> removed;
    {
      std::lock_guard lock(g_sessions_mutex);
      const auto found = g_sessions.find(static_cast<std::int64_t>(session_id));
      if (found != g_sessions.end()) {
        removed = std::move(found->second);
        g_sessions.erase(found);
      }
    }
  } catch (...) {
  }
}

jlong JNICALL GetCapabilities(JNIEnv*, jobject, jlong session_id) {
  try {
    const auto session = FindSession(session_id);
    return session == nullptr
               ? static_cast<jlong>(TOUCHPAD_CAPABILITY_NONE)
               : static_cast<jlong>(session->Capabilities());
  } catch (...) {
    return static_cast<jlong>(TOUCHPAD_CAPABILITY_NONE);
  }
}

void RegisterMethods(JNIEnv* env) {
  const jclass library_class =
      env->FindClass("dev/ideatouchpad/bridge/JniTouchpadSession$JniLibrary");
  if (library_class == nullptr) {
    return;
  }

  JNINativeMethod methods[] = {
      {const_cast<char*>("nativeVersion"), const_cast<char*>("()Ljava/lang/String;"),
       reinterpret_cast<void*>(NativeVersion)},
      {const_cast<char*>("createSession"), const_cast<char*>("(Ljava/lang/Object;)J"),
       reinterpret_cast<void*>(CreateSession)},
      {const_cast<char*>("startSession"), const_cast<char*>("(JJ)I"),
       reinterpret_cast<void*>(StartSession)},
      {const_cast<char*>("stopSession"), const_cast<char*>("(J)I"),
       reinterpret_cast<void*>(StopSession)},
      {const_cast<char*>("destroySession"), const_cast<char*>("(J)V"),
       reinterpret_cast<void*>(DestroySession)},
      {const_cast<char*>("capabilities"), const_cast<char*>("(J)J"),
       reinterpret_cast<void*>(GetCapabilities)},
  };

  env->RegisterNatives(
      library_class,
      methods,
      static_cast<jint>(std::size(methods)));
  env->DeleteLocalRef(library_class);
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
  JNIEnv* env = nullptr;
  if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8) != JNI_OK) {
    return JNI_ERR;
  }
  RegisterMethods(env);
  return JNI_VERSION_1_8;
}

