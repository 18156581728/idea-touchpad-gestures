package dev.ideatouchpad.core

import kotlin.math.abs
import kotlin.math.hypot

class GestureRecognizer(
  private var settings: GestureRecognitionSettings = GestureRecognitionSettings(),
) {
  private var active: TrackingGesture? = null
  private var cooldownUntilNanos: Long = Long.MIN_VALUE
  private var lastSequence: Long = Long.MIN_VALUE

  fun updateSettings(newSettings: GestureRecognitionSettings) {
    settings = newSettings
    reset()
  }

  fun reset() {
    active = null
    lastSequence = Long.MIN_VALUE
  }

  fun accept(event: GestureEvent): GestureDecision {
    if (!isValid(event)) {
      active = null
      return GestureDecision.Ignored(IgnoreReason.INVALID_EVENT)
    }
    if (event.sequence <= lastSequence) {
      return GestureDecision.Ignored(IgnoreReason.DUPLICATE_SEQUENCE)
    }
    lastSequence = event.sequence

    return when (event.type) {
      NativeEventType.BEGIN -> begin(event)
      NativeEventType.UPDATE -> update(event)
      NativeEventType.END -> end(event)
      NativeEventType.CANCEL -> cancel()
    }
  }

  private fun begin(event: GestureEvent): GestureDecision {
    if (event.fingerCount !in settings.enabledFingerCounts) {
      active = null
      return GestureDecision.Ignored(IgnoreReason.UNSUPPORTED_FINGER_COUNT)
    }

    active =
      TrackingGesture(
        fingerCount = event.fingerCount,
        startedAtNanos = event.timestampNanos,
        accumulatedX = event.deltaX,
        accumulatedY = event.deltaY,
      )
    return GestureDecision.Tracking
  }

  private fun update(event: GestureEvent): GestureDecision {
    val tracking = active ?: return GestureDecision.Ignored(IgnoreReason.NO_ACTIVE_GESTURE)
    if (tracking.fingerCount != event.fingerCount) {
      active = null
      return GestureDecision.Ignored(IgnoreReason.FINGER_COUNT_CHANGED)
    }

    active =
      tracking.copy(
        accumulatedX = tracking.accumulatedX + event.deltaX,
        accumulatedY = tracking.accumulatedY + event.deltaY,
      )
    return GestureDecision.Tracking
  }

  private fun end(event: GestureEvent): GestureDecision {
    val tracking = active ?: return GestureDecision.Ignored(IgnoreReason.NO_ACTIVE_GESTURE)
    active = null

    if (tracking.fingerCount != event.fingerCount) {
      return GestureDecision.Ignored(IgnoreReason.FINGER_COUNT_CHANGED)
    }
    if (tracking.fingerCount !in settings.enabledFingerCounts) {
      return GestureDecision.Ignored(IgnoreReason.UNSUPPORTED_FINGER_COUNT)
    }

    val totalX = tracking.accumulatedX + event.deltaX
    val totalY = tracking.accumulatedY + event.deltaY
    val travel = hypot(totalX, totalY)
    if (travel < settings.minimumTravel) {
      return GestureDecision.Ignored(IgnoreReason.BELOW_THRESHOLD)
    }

    val direction = resolveDirection(totalX, totalY, settings.directionRatio)
    if (direction == GestureDirection.AMBIGUOUS) {
      return GestureDecision.Ignored(IgnoreReason.AMBIGUOUS_DIRECTION)
    }
    if (event.timestampNanos < cooldownUntilNanos) {
      return GestureDecision.Ignored(IgnoreReason.COOLDOWN_ACTIVE)
    }

    cooldownUntilNanos = event.timestampNanos + settings.cooldownNanos
    return GestureDecision.Recognized(
      RecognizedGesture(
        key = GestureKey(tracking.fingerCount, direction),
        travel = travel,
        durationNanos = event.timestampNanos - tracking.startedAtNanos,
      ),
    )
  }

  private fun cancel(): GestureDecision {
    val hadActiveGesture = active != null
    active = null
    return if (hadActiveGesture) {
      GestureDecision.Cancelled
    } else {
      GestureDecision.Ignored(IgnoreReason.NO_ACTIVE_GESTURE)
    }
  }

  private fun isValid(event: GestureEvent): Boolean =
    event.sequence >= 0L &&
      event.fingerCount in 1..5 &&
      event.timestampNanos >= 0L &&
      event.deltaX.isFinite() &&
      event.deltaY.isFinite()

  private data class TrackingGesture(
    val fingerCount: Int,
    val startedAtNanos: Long,
    val accumulatedX: Double,
    val accumulatedY: Double,
  )
}

internal fun resolveDirection(
  dx: Double,
  dy: Double,
  ratio: Double,
): GestureDirection {
  val absX = abs(dx)
  val absY = abs(dy)
  return when {
    absX >= absY * ratio -> if (dx < 0) GestureDirection.LEFT else GestureDirection.RIGHT
    absY >= absX * ratio -> if (dy < 0) GestureDirection.UP else GestureDirection.DOWN
    else -> GestureDirection.AMBIGUOUS
  }
}
