package dev.ideatouchpad.settings

import dev.ideatouchpad.core.GestureBinding
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureSettingsSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TouchpadSettingsStateTest {
  @Test
  fun `default state exposes all four gestures`() {
    val snapshot = TouchpadSettingsState().toSnapshot()

    assertEquals(
      setOf(
        GestureKey(3, GestureDirection.LEFT),
        GestureKey(3, GestureDirection.RIGHT),
        GestureKey(3, GestureDirection.UP),
        GestureKey(3, GestureDirection.DOWN),
      ),
      snapshot.bindings.keys,
    )
  }

  @Test
  fun `snapshot round trip preserves configured binding`() {
    val key = GestureKey(3, GestureDirection.LEFT)
    val snapshot =
      GestureSettingsSnapshot(
        enabled = true,
        foregroundOnly = false,
        detailedLogging = true,
        cooldownMs = 400,
        minimumTravel = 0.5,
        directionRatio = 1.8,
        bindings =
          mapOf(
            key to
              GestureBinding(
                key = key,
                enabled = false,
                actionId = "Run",
                configured = true,
              ),
          ),
      )

    val roundTrip = snapshot.toState().toSnapshot()

    assertEquals(snapshot, roundTrip)
  }

  @Test
  fun `configuration codec round trip preserves every supported gesture`() {
    val bindings =
      defaultBindings()
        .map {
          val key = GestureKey(it.fingerCount, GestureDirection.valueOf(it.direction))
          key to
            GestureBinding(
              key = key,
              enabled = key.direction != GestureDirection.UP,
              actionId = "Action.${key.direction.name}",
              configured = true,
            )
        }.toMap()
    val snapshot =
      GestureSettingsSnapshot(
        enabled = false,
        foregroundOnly = false,
        detailedLogging = true,
        cooldownMs = 900,
        minimumTravel = 0.8,
        directionRatio = 2.0,
        bindings = bindings,
      )

    val decoded = TouchpadConfigCodec.decode(TouchpadConfigCodec.encode(snapshot))

    assertEquals(snapshot, decoded)
  }

  @Test
  fun `configuration codec rejects unsupported formats`() {
    val error =
      kotlin
        .runCatching {
          TouchpadConfigCodec.decode("formatVersion=99\n")
        }.exceptionOrNull()

    assertTrue(error is IllegalArgumentException)
  }

  @Test
  fun `all gestures disabled produces empty recognizer finger set`() {
    val bindings =
      defaultBindings()
        .map {
          GestureBinding(
            key = GestureKey(it.fingerCount, GestureDirection.valueOf(it.direction)),
            enabled = false,
          )
        }.associateBy { it.key }
    val snapshot = GestureSettingsSnapshot(bindings = bindings)

    assertTrue(snapshot.recognitionSettings().enabledFingerCounts.isEmpty())
  }
}
