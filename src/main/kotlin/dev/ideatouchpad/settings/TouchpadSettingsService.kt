package dev.ideatouchpad.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureSettingsSnapshot

@State(
  name = "TouchpadGestureSettings",
  storages = [Storage("touchpad-gestures.xml")],
)
class TouchpadSettingsService : PersistentStateComponent<TouchpadSettingsState> {
  private var settingsState = TouchpadSettingsState()
  private val defaultActionResolver = DefaultActionResolver()

  override fun getState(): TouchpadSettingsState = settingsState

  override fun loadState(state: TouchpadSettingsState) {
    settingsState = normalize(state)
  }

  fun snapshot(): GestureSettingsSnapshot = settingsState.toSnapshot()

  fun update(snapshot: GestureSettingsSnapshot) {
    settingsState = normalize(snapshot.toState())
    ApplicationManager
      .getApplication()
      .messageBus
      .syncPublisher(SettingsChangedListener.TOPIC)
      .settingsChanged()
  }

  fun resetToDefaults() {
    settingsState = normalize(TouchpadSettingsState())
    ApplicationManager
      .getApplication()
      .messageBus
      .syncPublisher(SettingsChangedListener.TOPIC)
      .settingsChanged()
  }

  private fun normalize(state: TouchpadSettingsState): TouchpadSettingsState {
    val byKey = state.bindings.associateBy { it.fingerCount to it.direction }
    val normalized = defaultBindings()
    normalized.forEach { defaultBinding ->
      val saved = byKey[defaultBinding.fingerCount to defaultBinding.direction]
      if (saved != null) {
        defaultBinding.enabled = saved.enabled
        defaultBinding.actionId = saved.actionId
        defaultBinding.configured = saved.configured
      }
      if (!defaultBinding.configured) {
        defaultBinding.actionId =
          defaultActionResolver.resolve(
            GestureKey(defaultBinding.fingerCount, GestureDirection.valueOf(defaultBinding.direction)),
          )
      }
    }
    return TouchpadSettingsState(
      schemaVersion = TouchpadSettingsState.CURRENT_SCHEMA_VERSION,
      enabled = state.enabled,
      foregroundOnly = state.foregroundOnly,
      detailedLogging = state.detailedLogging,
      cooldownMs = state.cooldownMs.coerceIn(0L, 5_000L),
      minimumTravel = state.minimumTravel.coerceIn(0.0, 10.0),
      directionRatio = state.directionRatio.coerceIn(1.0, 10.0),
      bindings = normalized,
    )
  }
}

fun interface SettingsChangedListener {
  fun settingsChanged()

  companion object {
    val TOPIC =
      com.intellij.util.messages.Topic.create(
        "dev.ideatouchpad.settings.changed",
        SettingsChangedListener::class.java,
      )
  }
}
