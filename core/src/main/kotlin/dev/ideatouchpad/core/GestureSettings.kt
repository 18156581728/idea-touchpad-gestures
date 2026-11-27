package dev.ideatouchpad.core

data class GestureBinding(
  val key: GestureKey,
  val enabled: Boolean = true,
  val actionId: String? = null,
  val configured: Boolean = false,
)

data class GestureSettingsSnapshot(
  val enabled: Boolean = true,
  val foregroundOnly: Boolean = true,
  val detailedLogging: Boolean = false,
  val cooldownMs: Long = 250L,
  val minimumTravel: Double = 0.35,
  val directionRatio: Double = 1.4,
  val bindings: Map<GestureKey, GestureBinding> = emptyMap(),
) {
  fun recognitionSettings(): GestureRecognitionSettings =
    GestureRecognitionSettings(
      enabledFingerCounts = bindings.filterValues { it.enabled }.keys.mapTo(mutableSetOf()) { it.fingerCount },
      minimumTravel = minimumTravel,
      directionRatio = directionRatio,
      cooldownNanos = cooldownMs * 1_000_000L,
    )
}
