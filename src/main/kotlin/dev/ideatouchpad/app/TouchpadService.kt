package dev.ideatouchpad.app

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import dev.ideatouchpad.bridge.JniTouchpadSession
import dev.ideatouchpad.bridge.NativeCapabilities
import dev.ideatouchpad.bridge.NativeStartResult
import dev.ideatouchpad.bridge.NativeTouchpadSession
import dev.ideatouchpad.core.GestureDecision
import dev.ideatouchpad.core.GestureEvent
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureRecognizer
import dev.ideatouchpad.core.GestureSettingsSnapshot
import dev.ideatouchpad.core.NativeEventType
import dev.ideatouchpad.settings.SettingsChangedListener
import dev.ideatouchpad.settings.TouchpadSettingsService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToLong

class TouchpadService : Disposable {
  private val diagnosticsLock = Any()
  private val log = logger<TouchpadService>()
  private val application = ApplicationManager.getApplication()
  private val settingsService = application.getService(TouchpadSettingsService::class.java)
  private val actionDispatcher = application.getService(ActionDispatcher::class.java)
  private val started = AtomicBoolean(false)
  private val eventExecutor: ExecutorService =
    Executors.newSingleThreadExecutor { runnable ->
      Thread(runnable, "Touchpad Gesture Event Processor").apply { isDaemon = true }
    }
  private val recentDiagnostics = ArrayDeque<GestureDiagnosticEvent>()
  private val gestureResults = mutableMapOf<GestureKey, GestureRuntimeResult>()

  private var session: NativeTouchpadSession? = null
  private var settingsSnapshot = settingsService.snapshot()
  private var recognizer = GestureRecognizer(settingsSnapshot.recognitionSettings())
  private var mappings: Map<GestureKey, String?> = emptyMap()

  @Volatile
  private var currentStatus: TouchpadStatus = TouchpadStatus.Disabled

  @Volatile
  private var nativeCapabilities: NativeCapabilities? = null

  fun status(): TouchpadStatus = currentStatus

  fun diagnosticsSnapshot(): TouchpadDiagnosticsSnapshot =
    synchronized(diagnosticsLock) {
      TouchpadDiagnosticsSnapshot(
        status = currentStatus,
        capabilities = nativeCapabilities,
        recentEvents = recentDiagnostics.toList(),
        gestureResults = gestureResults.toMap(),
      )
    }

  fun start() {
    if (!started.compareAndSet(false, true)) {
      return
    }

    application.messageBus.connect(this).subscribe(
      SettingsChangedListener.TOPIC,
      SettingsChangedListener { onSettingsChanged() },
    )
    eventExecutor.execute { startInternal() }
  }

  fun restart() {
    eventExecutor.execute {
      closeSession()
      recognizer.reset()
      startInternal()
    }
  }

  fun setEnabled(enabled: Boolean) {
    settingsService.update(settingsService.snapshot().copy(enabled = enabled))
  }

  private fun startInternal() {
    settingsSnapshot = settingsService.snapshot()
    mappings = settingsSnapshot.bindings.mapValues { it.value.actionId }
    recognizer.updateSettings(settingsSnapshot.recognitionSettings())
    if (!settingsSnapshot.enabled) {
      currentStatus = TouchpadStatus.Disabled
      nativeCapabilities = null
      return
    }

    currentStatus = TouchpadStatus.Starting
    val newSession =
      runCatching {
        JniTouchpadSession(
          eventReceiver = { event -> eventExecutor.execute { processEvent(event) } },
          errorReceiver = { code -> eventExecutor.execute { handleNativeError(code) } },
        )
      }.getOrElse { error ->
        currentStatus = TouchpadStatus.Failed(error.message ?: error.javaClass.simpleName)
        nativeCapabilities = null
        log.info("Touchpad native bridge is unavailable: ${error.message}")
        return
      }

    when (val result = newSession.start()) {
      is NativeStartResult.Started -> {
        session = newSession
        nativeCapabilities = result.capabilities
        currentStatus = TouchpadStatus.Running
        log.info(
          "Touchpad gestures started: backend=${result.capabilities.backend}, " +
            "version=${result.capabilities.nativeVersion}, threeFinger=${result.capabilities.supportsThreeFinger}",
        )
      }
      is NativeStartResult.Unavailable -> {
        newSession.close()
        nativeCapabilities = null
        currentStatus = TouchpadStatus.Failed(result.reason)
        log.info("Touchpad gestures unavailable: ${result.reason}", result.cause)
      }
    }
  }

  private fun processEvent(event: GestureEvent) {
    val decision = recognizer.accept(event)
    recordDiagnosticEvent(event, decision)
    when (decision) {
      GestureDecision.Tracking,
      GestureDecision.Cancelled,
      -> Unit
      is GestureDecision.Ignored -> Unit
      is GestureDecision.Recognized -> {
        val key = decision.gesture.key
        val actionId = mappings[key]
        log.info(
          "Touchpad gesture recognized: fingers=${key.fingerCount}, " +
            "direction=${key.direction}, actionId=${actionId ?: "none"}",
        )
        if (actionId == null) {
          recordGestureResult(
            key,
            null,
            "No action is mapped",
            decision.gesture.travel,
            decision.gesture.durationNanos,
          )
          return
        }
        if (settingsSnapshot.foregroundOnly && !application.isActive) {
          recordGestureResult(
            key,
            actionId,
            "IntelliJ IDEA was not in the foreground",
            decision.gesture.travel,
            decision.gesture.durationNanos,
          )
          return
        }
        recordGestureResult(
          key,
          actionId,
          "Dispatching",
          decision.gesture.travel,
          decision.gesture.durationNanos,
        )
        actionDispatcher.dispatch(actionId) { result ->
          val status =
            when (result) {
              ActionDispatchResult.Invoked -> "Action executed"
              is ActionDispatchResult.Failed -> "Action failed: ${result.reason}"
              is ActionDispatchResult.Unavailable -> "Action unavailable: ${result.reason}"
            }
          recordGestureResult(
            key,
            actionId,
            status,
            decision.gesture.travel,
            decision.gesture.durationNanos,
          )
          log.info("Touchpad gesture action result: actionId=$actionId, status=$status")
        }
      }
    }
  }

  private fun onSettingsChanged() {
    val snapshot = settingsService.snapshot()
    eventExecutor.execute { applySettings(snapshot) }
  }

  private fun applySettings(snapshot: GestureSettingsSnapshot) {
    settingsSnapshot = snapshot
    mappings = snapshot.bindings.mapValues { it.value.actionId }
    recognizer.updateSettings(snapshot.recognitionSettings())
    if (!snapshot.enabled) {
      closeSession()
      nativeCapabilities = null
      currentStatus = TouchpadStatus.Disabled
    } else if (session == null) {
      startInternal()
    }
  }

  private fun handleNativeError(code: Int) {
    log.warn("Native touchpad error $code")
    closeSession()
    nativeCapabilities = null
    currentStatus = TouchpadStatus.Failed("Native backend error code $code")
  }

  private fun recordDiagnosticEvent(
    event: GestureEvent,
    decision: GestureDecision,
  ) {
    if (event.type == NativeEventType.UPDATE && !settingsSnapshot.detailedLogging) {
      return
    }
    val direction =
      (decision as? GestureDecision.Recognized)?.gesture?.key?.direction
    val outcome =
      when (decision) {
        GestureDecision.Tracking -> "Tracking"
        GestureDecision.Cancelled -> "Cancelled"
        is GestureDecision.Recognized -> "Recognized"
        is GestureDecision.Ignored -> decision.reason.displayName()
      }
    synchronized(diagnosticsLock) {
      recentDiagnostics.addFirst(
        GestureDiagnosticEvent(
          timestampMillis = System.currentTimeMillis(),
          eventType = event.diagnosticType(),
          fingerCount = event.fingerCount,
          direction = direction,
          outcome = outcome,
          deltaX = event.deltaX.takeIf { settingsSnapshot.detailedLogging },
          deltaY = event.deltaY.takeIf { settingsSnapshot.detailedLogging },
        ),
      )
      while (recentDiagnostics.size > DIAGNOSTIC_CAPACITY) {
        recentDiagnostics.removeLast()
      }
    }
  }

  private fun recordGestureResult(
    key: GestureKey,
    actionId: String?,
    status: String,
    travel: Double,
    durationNanos: Long,
  ) {
    synchronized(diagnosticsLock) {
      gestureResults[key] =
        GestureRuntimeResult(
          direction = key.direction,
          lastRecognizedAtMillis = System.currentTimeMillis(),
          actionId = actionId,
          actionStatus = status,
          travel = travel,
          durationMillis = (durationNanos / 1_000_000.0).roundToLong(),
        )
    }
  }

  private fun closeSession() {
    session?.close()
    session = null
  }

  override fun dispose() {
    closeSession()
    eventExecutor.shutdownNow()
  }

  private companion object {
    const val DIAGNOSTIC_CAPACITY = 64
  }
}

sealed interface TouchpadStatus {
  data object Disabled : TouchpadStatus

  data object Starting : TouchpadStatus

  data object Running : TouchpadStatus

  data class Failed(
    val reason: String,
  ) : TouchpadStatus
}
