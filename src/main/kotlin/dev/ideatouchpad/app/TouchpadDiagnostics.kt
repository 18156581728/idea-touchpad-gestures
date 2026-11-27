package dev.ideatouchpad.app

import dev.ideatouchpad.bridge.NativeCapabilities
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureEvent
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.IgnoreReason

data class TouchpadDiagnosticsSnapshot(
  val status: TouchpadStatus,
  val capabilities: NativeCapabilities?,
  val recentEvents: List<GestureDiagnosticEvent>,
  val gestureResults: Map<GestureKey, GestureRuntimeResult>,
)

data class GestureDiagnosticEvent(
  val timestampMillis: Long,
  val eventType: String,
  val fingerCount: Int,
  val direction: GestureDirection?,
  val outcome: String,
  val deltaX: Double?,
  val deltaY: Double?,
)

data class GestureRuntimeResult(
  val direction: GestureDirection,
  val lastRecognizedAtMillis: Long,
  val actionId: String?,
  val actionStatus: String,
  val travel: Double,
  val durationMillis: Long,
)

internal fun IgnoreReason.displayName(): String =
  when (this) {
    IgnoreReason.DUPLICATE_SEQUENCE -> "duplicate frame"
    IgnoreReason.INVALID_EVENT -> "invalid event"
    IgnoreReason.NO_ACTIVE_GESTURE -> "no active gesture"
    IgnoreReason.FINGER_COUNT_CHANGED -> "finger count changed"
    IgnoreReason.UNSUPPORTED_FINGER_COUNT -> "unsupported finger count"
    IgnoreReason.BELOW_THRESHOLD -> "below travel threshold"
    IgnoreReason.AMBIGUOUS_DIRECTION -> "ambiguous direction"
    IgnoreReason.COOLDOWN_ACTIVE -> "cooldown active"
  }

internal fun GestureEvent.diagnosticType(): String = type.name
