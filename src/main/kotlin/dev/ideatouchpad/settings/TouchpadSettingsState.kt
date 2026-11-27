package dev.ideatouchpad.settings

import dev.ideatouchpad.core.GestureBinding
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureSettingsSnapshot

data class TouchpadSettingsState(
  var schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  var enabled: Boolean = true,
  var foregroundOnly: Boolean = true,
  var detailedLogging: Boolean = false,
  var cooldownMs: Long = 250L,
  var minimumTravel: Double = 0.35,
  var directionRatio: Double = 1.4,
  var bindings: MutableList<GestureBindingState> = defaultBindings(),
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
  }
}

data class GestureBindingState(
  var fingerCount: Int = 3,
  var direction: String = GestureDirection.LEFT.name,
  var enabled: Boolean = true,
  var actionId: String? = null,
  var configured: Boolean = false,
)

fun defaultBindings(): MutableList<GestureBindingState> =
  mutableListOf(
    GestureBindingState(direction = GestureDirection.LEFT.name),
    GestureBindingState(direction = GestureDirection.RIGHT.name),
    GestureBindingState(direction = GestureDirection.DOWN.name),
    GestureBindingState(direction = GestureDirection.UP.name),
  )

fun TouchpadSettingsState.toSnapshot(): GestureSettingsSnapshot {
  val normalizedBindings =
    bindings
      .mapNotNull { state ->
        val direction = runCatching { GestureDirection.valueOf(state.direction) }.getOrNull() ?: return@mapNotNull null
        val key = GestureKey(state.fingerCount, direction)
        key to
          GestureBinding(
            key = key,
            enabled = state.enabled,
            actionId = state.actionId,
            configured = state.configured,
          )
      }.toMap()

  return GestureSettingsSnapshot(
    enabled = enabled,
    foregroundOnly = foregroundOnly,
    detailedLogging = detailedLogging,
    cooldownMs = cooldownMs.coerceIn(0L, 5_000L),
    minimumTravel = minimumTravel.coerceIn(0.0, 10.0),
    directionRatio = directionRatio.coerceIn(1.0, 10.0),
    bindings = normalizedBindings,
  )
}

fun GestureSettingsSnapshot.toState(): TouchpadSettingsState =
  TouchpadSettingsState(
    enabled = enabled,
    foregroundOnly = foregroundOnly,
    detailedLogging = detailedLogging,
    cooldownMs = cooldownMs,
    minimumTravel = minimumTravel,
    directionRatio = directionRatio,
    bindings =
      bindings.values
        .sortedWith(compareBy({ it.key.fingerCount }, { it.key.direction.ordinal }))
        .mapTo(mutableListOf()) { binding ->
          GestureBindingState(
            fingerCount = binding.key.fingerCount,
            direction = binding.key.direction.name,
            enabled = binding.enabled,
            actionId = binding.actionId,
            configured = binding.configured,
          )
        },
  )
