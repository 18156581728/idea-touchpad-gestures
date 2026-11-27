package dev.ideatouchpad.settings

import com.intellij.AbstractBundle
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.TouchpadGesturesBundle"

object TouchpadGesturesBundle : AbstractBundle(BUNDLE) {
  fun message(
    @PropertyKey(resourceBundle = BUNDLE) key: String,
    vararg params: Any,
  ): String = getMessage(key, *params)
}
