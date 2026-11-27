package dev.ideatouchpad.app

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project

data class TouchpadOnboardingState(
  var notificationShown: Boolean = false,
)

@State(
  name = "TouchpadGestureOnboarding",
  storages = [Storage("touchpad-gestures-onboarding.xml")],
)
class TouchpadOnboardingService : PersistentStateComponent<TouchpadOnboardingState> {
  private var state = TouchpadOnboardingState()

  override fun getState(): TouchpadOnboardingState = state

  override fun loadState(state: TouchpadOnboardingState) {
    this.state = state
  }

  fun showNotificationOnce(project: Project) {
    if (state.notificationShown) {
      return
    }
    state.notificationShown = true
    ApplicationManager.getApplication().invokeLater {
      NotificationGroupManager
        .getInstance()
        .getNotificationGroup(NOTIFICATION_GROUP)
        .createNotification(
          "Windows touchpad gestures",
          "Three-finger gestures are handled only while IntelliJ IDEA is in the foreground. " +
            "Windows system touchpad gestures may need to be disabled if they take priority. " +
            "Verify the device status and gesture mappings in Settings | Tools | Touchpad Gestures.",
          NotificationType.INFORMATION,
        ).addAction(
          NotificationAction.createSimpleExpiring("Open settings") {
            ShowSettingsUtil.getInstance().showSettingsDialog(project, "Touchpad Gestures")
          },
        ).notify(project)
    }
  }

  private companion object {
    const val NOTIFICATION_GROUP = "Touchpad Gestures"
  }
}
