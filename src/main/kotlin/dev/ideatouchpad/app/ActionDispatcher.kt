package dev.ideatouchpad.app

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import java.util.concurrent.atomic.AtomicBoolean

class ActionDispatcher {
  private val log = logger<ActionDispatcher>()

  fun dispatch(
    actionId: String,
    onResult: (ActionDispatchResult) -> Unit = {},
  ) {
    val action = ActionManager.getInstance().getAction(actionId)
    if (action !is AnAction) {
      log.warn("Touchpad gesture references unknown action '$actionId'")
      onResult(ActionDispatchResult.Unavailable("Action is not registered"))
      return
    }

    ApplicationManager.getApplication().invokeLater {
      val resultReported = AtomicBoolean(false)

      fun report(result: ActionDispatchResult) {
        if (resultReported.compareAndSet(false, true)) {
          onResult(result)
        }
      }
      runCatching {
        val callback =
          ActionManager
            .getInstance()
            .tryToExecute(action, null, null, ActionPlaces.UNKNOWN, true)
        callback.doWhenProcessed {
          if (callback.isDone) {
            report(ActionDispatchResult.Invoked)
          } else {
            val reason = callback.error ?: "Action was rejected in the current context"
            log.debug("Touchpad gesture action '$actionId' was not executed: $reason")
            report(ActionDispatchResult.Unavailable(reason))
          }
        }
      }.onFailure { error ->
        log.warn("Touchpad gesture action '$actionId' failed", error)
        report(ActionDispatchResult.Failed(error.javaClass.simpleName))
      }
    }
  }
}

sealed interface ActionDispatchResult {
  data object Invoked : ActionDispatchResult

  data class Unavailable(
    val reason: String,
  ) : ActionDispatchResult

  data class Failed(
    val reason: String,
  ) : ActionDispatchResult
}
