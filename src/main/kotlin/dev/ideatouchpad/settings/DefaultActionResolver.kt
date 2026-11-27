package dev.ideatouchpad.settings

import com.intellij.openapi.actionSystem.ActionManager
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.actionIdCandidates
import dev.ideatouchpad.core.defaultGestureActions

class DefaultActionResolver(
  private val actionManager: ActionManager = ActionManager.getInstance(),
) {
  fun resolve(key: GestureKey): String? {
    val semanticAction = defaultGestureActions[key] ?: return null
    return actionIdCandidates[semanticAction]
      ?.firstOrNull { actionId -> actionManager.getAction(actionId) != null }
  }
}
