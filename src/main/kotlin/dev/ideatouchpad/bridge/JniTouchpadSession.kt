package dev.ideatouchpad.bridge

import com.intellij.openapi.diagnostic.logger
import dev.ideatouchpad.core.GestureEvent
import dev.ideatouchpad.core.GestureSource
import dev.ideatouchpad.core.NativeEventType
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

class JniTouchpadSession(
  private val eventReceiver: NativeEventReceiver,
  private val errorReceiver: NativeErrorReceiver,
) : NativeTouchpadSession {
  private val log = logger<JniTouchpadSession>()
  private val started = AtomicBoolean(false)
  private val library = loadLibrary()
  private val sessionId = library.createSession(NativeSink())

  override fun start(): NativeStartResult {
    if (sessionId == 0L) {
      return NativeStartResult.Unavailable("Native touchpad session could not be created")
    }
    if (!started.compareAndSet(false, true)) {
      return NativeStartResult.Unavailable("Native touchpad session is already running")
    }

    val status = library.startSession(sessionId, 0L)
    if (status != 0) {
      started.set(false)
      return NativeStartResult.Unavailable(
        statusMessage(status),
      )
    }

    val capabilityBits = library.capabilities(sessionId)
    return NativeStartResult.Started(
      NativeCapabilities(
        isWindows11 = capabilityBits and CAPABILITY_WINDOWS_11 != 0L,
        isPrecisionTouchpad = capabilityBits and CAPABILITY_PRECISION_TOUCHPAD != 0L,
        supportsThreeFinger = capabilityBits and CAPABILITY_THREE_FINGER != 0L,
        supportsFourFinger = capabilityBits and CAPABILITY_FOUR_FINGER != 0L,
        nativeVersion = library.nativeVersion(),
        backend = "WinRT",
      ),
    )
  }

  override fun close() {
    if (started.getAndSet(false)) {
      runCatching { library.stopSession(sessionId) }
        .onFailure { log.warn("Failed to stop native touchpad session", it) }
    }
    if (sessionId != 0L) {
      runCatching { library.destroySession(sessionId) }
        .onFailure { log.warn("Failed to destroy native touchpad session", it) }
    }
  }

  internal fun nativeVersion(): String = library.nativeVersion()

  private inner class NativeSink {
    @Suppress("unused")
    fun onNativeEvent(
      callbackSessionId: Long,
      sequence: Long,
      eventType: Int,
      fingerCount: Int,
      deltaX: Double,
      deltaY: Double,
      timestampNanos: Long,
      source: Int,
    ) {
      if (callbackSessionId != sessionId || !started.get()) {
        return
      }
      val type =
        when (eventType) {
          EVENT_BEGIN -> NativeEventType.BEGIN
          EVENT_UPDATE -> NativeEventType.UPDATE
          EVENT_END -> NativeEventType.END
          EVENT_CANCEL -> NativeEventType.CANCEL
          else -> return
        }
      eventReceiver.onEvent(
        GestureEvent(
          sequence = sequence,
          type = type,
          fingerCount = fingerCount,
          deltaX = deltaX,
          deltaY = deltaY,
          timestampNanos = timestampNanos,
          source =
            if (source ==
              SOURCE_WHEEL_FALLBACK
            ) {
              GestureSource.WHEEL_FALLBACK
            } else {
              GestureSource.PRECISION_TOUCHPAD
            },
        ),
      )
    }

    @Suppress("unused")
    fun onNativeError(
      callbackSessionId: Long,
      code: Int,
    ) {
      if (callbackSessionId == sessionId && started.get()) {
        errorReceiver.onError(code)
      }
    }
  }

  private class JniLibrary {
    external fun nativeVersion(): String

    external fun createSession(sink: Any): Long

    external fun startSession(
      sessionId: Long,
      ideWindowHandle: Long,
    ): Int

    external fun stopSession(sessionId: Long): Int

    external fun destroySession(sessionId: Long)

    external fun capabilities(sessionId: Long): Long
  }

  private fun loadLibrary(): JniLibrary {
    check(System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
      "Touchpad gestures require Windows"
    }
    val architecture =
      when (System.getProperty("os.arch").lowercase()) {
        "x86_64", "amd64" -> "win-x64"
        "aarch64", "arm64" -> "win-arm64"
        else -> error("Unsupported CPU architecture: ${System.getProperty("os.arch")}")
      }

    val resourceName = "native/$architecture/touchpad_bridge.dll"
    val resource =
      JniTouchpadSession::class.java.classLoader.getResourceAsStream(resourceName)
        ?: error("Missing native resource $resourceName")
    val tempDirectory = Files.createTempDirectory("ideatouchpad-native-")
    val libraryPath = tempDirectory.resolve("touchpad_bridge.dll")
    resource.use { input ->
      Files.copy(input, libraryPath, StandardCopyOption.REPLACE_EXISTING)
    }
    registerCleanup(tempDirectory)
    System.load(libraryPath.toAbsolutePath().toString())
    return JniLibrary()
  }

  private fun registerCleanup(path: Path) {
    Runtime.getRuntime().addShutdownHook(
      Thread {
        runCatching {
          Files.deleteIfExists(path.resolve("touchpad_bridge.dll"))
          Files.deleteIfExists(path)
        }
      },
    )
  }

  private fun statusMessage(status: Int): String =
    when (status) {
      STATUS_UNSUPPORTED ->
        "Windows did not report a supported Precision Touchpad gesture controller"
      STATUS_INVALID_SESSION -> "The native touchpad session is no longer valid"
      STATUS_ALREADY_STARTED -> "The native touchpad session is already running"
      STATUS_INITIALIZATION_FAILED -> "The native touchpad backend failed to initialize"
      STATUS_INTERNAL_ERROR -> "The native touchpad backend reported an internal error"
      else -> "Native touchpad start failed with code $status"
    }

  companion object {
    private const val EVENT_BEGIN = 1
    private const val EVENT_UPDATE = 2
    private const val EVENT_END = 3
    private const val EVENT_CANCEL = 4

    private const val SOURCE_PRECISION_TOUCHPAD = 1
    private const val SOURCE_WHEEL_FALLBACK = 2

    private const val CAPABILITY_WINDOWS_11 = 1L
    private const val CAPABILITY_PRECISION_TOUCHPAD = 1L shl 1
    private const val CAPABILITY_THREE_FINGER = 1L shl 2
    private const val CAPABILITY_FOUR_FINGER = 1L shl 3

    private const val STATUS_UNSUPPORTED = 1
    private const val STATUS_INVALID_SESSION = 2
    private const val STATUS_ALREADY_STARTED = 3
    private const val STATUS_INITIALIZATION_FAILED = 4
    private const val STATUS_INTERNAL_ERROR = 5
  }
}
