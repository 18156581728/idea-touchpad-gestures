package dev.ideatouchpad.bridge

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class JniTouchpadSessionSmokeTest {
  @Test
  fun `native library registers JNI methods`() {
    assumeTrue(System.getProperty("os.name").startsWith("Windows", ignoreCase = true))
    assumeTrue(System.getProperty("os.arch") in setOf("amd64", "x86_64"))

    val session = JniTouchpadSession(eventReceiver = {}, errorReceiver = {})
    try {
      assertEquals("0.2.1", session.nativeVersion())
    } finally {
      session.close()
    }
  }
}
