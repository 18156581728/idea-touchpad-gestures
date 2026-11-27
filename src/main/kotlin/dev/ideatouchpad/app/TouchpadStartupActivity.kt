package dev.ideatouchpad.app

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.StartupActivity

class TouchpadStartupActivity : StartupActivity.DumbAware {
  override fun runActivity(project: Project) {
    val application = ApplicationManager.getApplication()
    application.getService(TouchpadService::class.java).start()
    application.getService(TouchpadOnboardingService::class.java).showNotificationOnce(project)
  }
}
