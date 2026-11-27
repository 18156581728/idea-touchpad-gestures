package dev.ideatouchpad.core

sealed interface GestureDecision {
  data object Tracking : GestureDecision

  data object Cancelled : GestureDecision

  data class Recognized(
    val gesture: RecognizedGesture,
  ) : GestureDecision

  data class Ignored(
    val reason: IgnoreReason,
  ) : GestureDecision
}

enum class IgnoreReason {
  DUPLICATE_SEQUENCE,
  INVALID_EVENT,
  NO_ACTIVE_GESTURE,
  FINGER_COUNT_CHANGED,
  UNSUPPORTED_FINGER_COUNT,
  BELOW_THRESHOLD,
  AMBIGUOUS_DIRECTION,
  COOLDOWN_ACTIVE,
}
