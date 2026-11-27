package dev.ideatouchpad.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class GestureRecognizerTest {
  private val recognizer = GestureRecognizer()
  private var nextSequence = 0L
  private var now = 1_000_000_000L

  @Test
  fun `recognizes all supported directions`() {
    val cases =
      listOf(
        Pair(-1.0, 0.0) to GestureDirection.LEFT,
        Pair(1.0, 0.0) to GestureDirection.RIGHT,
        Pair(0.0, -1.0) to GestureDirection.UP,
        Pair(0.0, 1.0) to GestureDirection.DOWN,
      )

    cases.forEach { (delta, expectedDirection) ->
      recognizer.reset()
      cooldown()
      event(NativeEventType.BEGIN, delta.first * 0.1, delta.second * 0.1)
      event(NativeEventType.UPDATE, delta.first * 0.5, delta.second * 0.5)
      val result = event(NativeEventType.END, delta.first * 0.5, delta.second * 0.5)

      val recognized = assertInstanceOf(GestureDecision.Recognized::class.java, result)
      assertEquals(expectedDirection, recognized.gesture.key.direction)
    }
  }

  @Test
  fun `accumulates updates before end`() {
    event(NativeEventType.BEGIN, 0.05, 0.0)
    assertEquals(GestureDecision.Tracking, event(NativeEventType.UPDATE, 0.2, 0.0))
    val result = event(NativeEventType.END, 0.2, 0.0)

    val recognized = assertInstanceOf(GestureDecision.Recognized::class.java, result)
    assertEquals(GestureDirection.RIGHT, recognized.gesture.key.direction)
  }

  @Test
  fun `rejects ambiguous directions`() {
    event(NativeEventType.BEGIN, 0.1, 0.1)
    val result = event(NativeEventType.END, 0.25, 0.25)

    assertIgnored(IgnoreReason.AMBIGUOUS_DIRECTION, result)
  }

  @Test
  fun `rejects travel below threshold`() {
    event(NativeEventType.BEGIN, 0.05, 0.0)
    val result = event(NativeEventType.END, 0.1, 0.0)

    assertIgnored(IgnoreReason.BELOW_THRESHOLD, result)
  }

  @Test
  fun `ignores unsupported finger counts`() {
    val result = event(NativeEventType.BEGIN, 0.5, 0.0, fingerCount = 2)

    assertIgnored(IgnoreReason.UNSUPPORTED_FINGER_COUNT, result)
  }

  @Test
  fun `cancels active gesture without recognition`() {
    event(NativeEventType.BEGIN, 0.2, 0.0)
    assertEquals(GestureDecision.Cancelled, event(NativeEventType.CANCEL, 0.3, 0.0))
  }

  @Test
  fun `ignores duplicate and out of order frames`() {
    val first = event(NativeEventType.BEGIN, 0.1, 0.0)
    assertEquals(GestureDecision.Tracking, first)

    val duplicate =
      GestureEvent(
        sequence = nextSequence - 1,
        type = NativeEventType.UPDATE,
        fingerCount = 3,
        deltaX = 0.1,
        deltaY = 0.0,
        timestampNanos = now,
        source = GestureSource.PRECISION_TOUCHPAD,
      )
    assertIgnored(IgnoreReason.DUPLICATE_SEQUENCE, recognizer.accept(duplicate))
  }

  @Test
  fun `enforces cooldown`() {
    event(NativeEventType.BEGIN, 0.4, 0.0)
    assertInstanceOf(GestureDecision.Recognized::class.java, event(NativeEventType.END, 0.0, 0.0))

    event(NativeEventType.BEGIN, 0.4, 0.0)
    assertIgnored(IgnoreReason.COOLDOWN_ACTIVE, event(NativeEventType.END, 0.0, 0.0))
  }

  @Test
  fun `finger count change cancels tracking`() {
    event(NativeEventType.BEGIN, 0.1, 0.0)
    val result = event(NativeEventType.UPDATE, 0.2, 0.0, fingerCount = 4)

    assertIgnored(IgnoreReason.FINGER_COUNT_CHANGED, result)
  }

  @Test
  fun `disabled gestures reject all finger counts`() {
    recognizer.updateSettings(GestureRecognitionSettings(enabledFingerCounts = emptySet()))
    val result = event(NativeEventType.BEGIN, 0.2, 0.0)

    assertIgnored(IgnoreReason.UNSUPPORTED_FINGER_COUNT, result)
  }

  @Test
  fun `recognizer can accept two-finger input when explicitly enabled`() {
    recognizer.updateSettings(GestureRecognitionSettings(enabledFingerCounts = setOf(2)))
    event(NativeEventType.BEGIN, -0.2, 0.0, fingerCount = 2)
    val result = event(NativeEventType.END, -0.3, 0.0, fingerCount = 2)

    val recognized = assertInstanceOf(GestureDecision.Recognized::class.java, result)
    assertEquals(GestureKey(2, GestureDirection.LEFT), recognized.gesture.key)
  }

  private fun event(
    type: NativeEventType,
    deltaX: Double,
    deltaY: Double,
    fingerCount: Int = 3,
  ): GestureDecision {
    now += 10_000_000L
    return recognizer.accept(
      GestureEvent(
        sequence = nextSequence++,
        type = type,
        fingerCount = fingerCount,
        deltaX = deltaX,
        deltaY = deltaY,
        timestampNanos = now,
        source = GestureSource.PRECISION_TOUCHPAD,
      ),
    )
  }

  private fun cooldown() {
    now += 300_000_000L
  }

  private fun assertIgnored(
    reason: IgnoreReason,
    decision: GestureDecision,
  ) {
    val ignored = assertInstanceOf(GestureDecision.Ignored::class.java, decision)
    assertEquals(reason, ignored.reason)
  }
}
