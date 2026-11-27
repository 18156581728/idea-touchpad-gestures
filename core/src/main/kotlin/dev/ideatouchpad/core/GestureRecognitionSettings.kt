package dev.ideatouchpad.core

data class GestureRecognitionSettings(
  val enabledFingerCounts: Set<Int> = setOf(3),
  val minimumTravel: Double = 0.35,
  val directionRatio: Double = 1.4,
  val cooldownNanos: Long = 250_000_000L,
) {
  init {
    require(enabledFingerCounts.all { it in 1..5 }) { "Finger counts must be in 1..5" }
    require(minimumTravel >= 0.0) { "Minimum travel must not be negative" }
    require(directionRatio >= 1.0) { "Direction ratio must be at least 1.0" }
    require(cooldownNanos >= 0L) { "Cooldown must not be negative" }
  }
}
