package dev.ideatouchpad.core

enum class GestureDirection {
  LEFT,
  RIGHT,
  UP,
  DOWN,
  AMBIGUOUS,
}

enum class NativeEventType {
  BEGIN,
  UPDATE,
  END,
  CANCEL,
}

enum class GestureSource {
  PRECISION_TOUCHPAD,
  WHEEL_FALLBACK,
}

data class GestureKey(
  val fingerCount: Int,
  val direction: GestureDirection,
)

data class GestureEvent(
  val sequence: Long,
  val type: NativeEventType,
  val fingerCount: Int,
  val deltaX: Double,
  val deltaY: Double,
  val timestampNanos: Long,
  val source: GestureSource,
)

data class RecognizedGesture(
  val key: GestureKey,
  val travel: Double,
  val durationNanos: Long,
)
