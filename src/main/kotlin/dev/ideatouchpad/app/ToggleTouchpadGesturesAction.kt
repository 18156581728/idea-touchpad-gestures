package dev.ideatouchpad.app

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager

class ToggleTouchpadGesturesAction : AnAction() {
  override fun actionPerformed(event: AnActionEvent) {
    val application = ApplicationManager.getApplication()
    val settings = application.getService(dev.ideatouchpad.settings.TouchpadSettingsService::class.java)
    application.getService(TouchpadService::class.java).setEnabled(!settings.snapshot().enabled)
  }

  override fun update(event: AnActionEvent) {
    val enabled =
      ApplicationManager
        .getApplication()
        .getService(dev.ideatouchpad.settings.TouchpadSettingsService::class.java)
        .snapshot()
        .enabled
    event.presentation.text =
      if (enabled) "Pause Touchpad Gestures" else "Resume Touchpad Gestures"
  }

  override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
}
