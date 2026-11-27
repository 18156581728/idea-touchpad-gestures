package dev.ideatouchpad.bridge

import dev.ideatouchpad.core.GestureEvent

data class NativeCapabilities(
  val isWindows11: Boolean,
  val isPrecisionTouchpad: Boolean,
  val supportsThreeFinger: Boolean,
  val supportsFourFinger: Boolean,
  val nativeVersion: String,
  val backend: String,
)

sealed interface NativeStartResult {
  data class Started(
    val capabilities: NativeCapabilities,
  ) : NativeStartResult

  data class Unavailable(
    val reason: String,
    val cause: Throwable? = null,
  ) : NativeStartResult
}

fun interface NativeEventReceiver {
  fun onEvent(event: GestureEvent)
}

fun interface NativeErrorReceiver {
  fun onError(code: Int)
}

interface NativeTouchpadSession : AutoCloseable {
  fun start(): NativeStartResult

  override fun close()
}
