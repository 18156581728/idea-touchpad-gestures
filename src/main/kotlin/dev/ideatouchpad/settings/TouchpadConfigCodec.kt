package dev.ideatouchpad.settings

import dev.ideatouchpad.core.GestureBinding
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureSettingsSnapshot
import java.util.Properties

object TouchpadConfigCodec {
  private const val FORMAT_VERSION = "1"

  fun encode(snapshot: GestureSettingsSnapshot): String {
    val properties =
      Properties().apply {
        setProperty("formatVersion", FORMAT_VERSION)
        setProperty("enabled", snapshot.enabled.toString())
        setProperty("foregroundOnly", snapshot.foregroundOnly.toString())
        setProperty("detailedLogging", snapshot.detailedLogging.toString())
        setProperty("cooldownMs", snapshot.cooldownMs.toString())
        setProperty("minimumTravel", snapshot.minimumTravel.toString())
        setProperty("directionRatio", snapshot.directionRatio.toString())
        snapshot.bindings.toSortedMap(gestureKeyComparator).forEach { (key, binding) ->
          val prefix = bindingPrefix(key)
          setProperty("$prefix.enabled", binding.enabled.toString())
          setProperty("$prefix.configured", binding.configured.toString())
          binding.actionId?.let { setProperty("$prefix.actionId", it) }
        }
      }
    return properties.storeToString()
  }

  fun decode(text: String): GestureSettingsSnapshot {
    val properties =
      Properties().apply {
        load(text.reader())
      }
    require(properties.getProperty("formatVersion") == FORMAT_VERSION) {
      "Unsupported touchpad configuration version"
    }

    val bindings =
      properties
        .stringPropertyNames()
        .mapNotNull { property ->
          val match = GESTURE_PROPERTY.matchEntire(property) ?: return@mapNotNull null
          val fingerCount = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
          val direction =
            runCatching { GestureDirection.valueOf(match.groupValues[2]) }.getOrNull()
              ?: return@mapNotNull null
          if (fingerCount !in 1..5 || direction == GestureDirection.AMBIGUOUS) {
            return@mapNotNull null
          }
          GestureKey(fingerCount, direction)
        }.toSet()
        .associateWith { key ->
          val prefix = bindingPrefix(key)
          GestureBinding(
            key = key,
            enabled = properties.booleanValue("$prefix.enabled", true),
            actionId = properties.getProperty("$prefix.actionId"),
            configured = properties.booleanValue("$prefix.configured", false),
          )
        }

    return GestureSettingsSnapshot(
      enabled = properties.booleanValue("enabled", true),
      foregroundOnly = properties.booleanValue("foregroundOnly", true),
      detailedLogging = properties.booleanValue("detailedLogging", false),
      cooldownMs = properties.longValue("cooldownMs", 250L).coerceIn(0L, 5_000L),
      minimumTravel = properties.doubleValue("minimumTravel", 0.35).coerceIn(0.0, 10.0),
      directionRatio = properties.doubleValue("directionRatio", 1.4).coerceIn(1.0, 10.0),
      bindings = bindings,
    )
  }

  private fun bindingPrefix(key: GestureKey): String = "gesture.${key.fingerCount}.${key.direction.name}"

  private fun Properties.booleanValue(
    key: String,
    defaultValue: Boolean,
  ): Boolean = getProperty(key)?.toBooleanStrictOrNull() ?: defaultValue

  private fun Properties.longValue(
    key: String,
    defaultValue: Long,
  ): Long = getProperty(key)?.toLongOrNull() ?: defaultValue

  private fun Properties.doubleValue(
    key: String,
    defaultValue: Double,
  ): Double = getProperty(key)?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: defaultValue

  private fun Properties.storeToString(): String =
    java.io
      .StringWriter()
      .also { store(it, "Touchpad Gestures configuration") }
      .toString()

  private val gestureKeyComparator =
    compareBy<GestureKey>({ it.fingerCount }, { it.direction.ordinal })

  private val GESTURE_PROPERTY =
    Regex("""gesture\.(\d)\.(LEFT|RIGHT|UP|DOWN)\.(?:enabled|configured|actionId)""")
}
