package dev.ideatouchpad.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import dev.ideatouchpad.app.GestureDiagnosticEvent
import dev.ideatouchpad.app.TouchpadDiagnosticsSnapshot
import dev.ideatouchpad.app.TouchpadService
import dev.ideatouchpad.app.TouchpadStatus
import dev.ideatouchpad.core.GestureBinding
import dev.ideatouchpad.core.GestureDirection
import dev.ideatouchpad.core.GestureKey
import dev.ideatouchpad.core.GestureSettingsSnapshot
import java.awt.BorderLayout
import java.awt.Dimension
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.swing.JComponent
import javax.swing.JFileChooser
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.filechooser.FileNameExtensionFilter

class TouchpadConfigurable : Configurable {
  private val application = ApplicationManager.getApplication()
  private val settingsService = application.getService(TouchpadSettingsService::class.java)
  private val touchpadService = application.getService(TouchpadService::class.java)
  private val defaultActionResolver = DefaultActionResolver()
  private val actionChoices = loadActionDescriptors()

  private var rootPanel: JPanel? = null
  private var draft: MutableGestureSettings? = null
  private val statusLabel = JBLabel()
  private val feedbackLabel = JBLabel()
  private val diagnosticsArea =
    JBTextArea().apply {
      isEditable = false
      lineWrap = true
      wrapStyleWord = true
      rows = 10
      columns = 60
    }

  override fun getDisplayName(): String = TouchpadGesturesBundle.message("configurable.displayName")

  override fun createComponent(): JComponent {
    draft = MutableGestureSettings.fromSnapshot(settingsService.snapshot())
    return JPanel(BorderLayout()).apply {
      border = JBUI.Borders.empty(12)
      rootPanel = this
      render()
    }
  }

  override fun isModified(): Boolean {
    val current = draft ?: return false
    return current.toSnapshotOrNull()?.let { it != settingsService.snapshot() } ?: true
  }

  override fun apply() {
    val snapshot =
      draft?.toSnapshotOrNull()
        ?: throw ConfigurationException(
          TouchpadGesturesBundle.message("configurable.error.invalidNumbers"),
        )
    settingsService.update(snapshot)
    feedbackLabel.text = "Settings applied."
  }

  override fun reset() {
    draft = MutableGestureSettings.fromSnapshot(settingsService.snapshot())
    feedbackLabel.text = ""
    render()
  }

  override fun disposeUIResources() {
    rootPanel?.removeAll()
    rootPanel = null
    draft = null
  }

  private fun render() {
    val current = draft ?: return
    val content = buildPanel(current)
    rootPanel?.apply {
      removeAll()
      add(content, BorderLayout.CENTER)
      revalidate()
      repaint()
    }
    updateStatus()
  }

  private fun buildPanel(current: MutableGestureSettings): DialogPanel =
    panel {
      row {
        label("<html><b>${TouchpadGesturesBundle.message("configurable.status")}</b></html>")
        cell(statusLabel)
        button(TouchpadGesturesBundle.message("configurable.refresh")) {
          updateStatus()
        }
        button("Reset all") {
          draft =
            createDefaultDraft(
              current.cooldownMs,
              current.minimumTravel,
              current.directionRatio,
            )
          feedbackLabel.text = "Default settings restored in this editor. Click Apply to save."
          render()
        }
      }
      row {
        cell(feedbackLabel).resizableColumn()
      }
      row {
        button("Import configuration") {
          chooseFile(save = false)?.let(::importConfiguration)
        }
        button("Export configuration") {
          chooseFile(save = true)?.let(::exportConfiguration)
        }
      }
      separator()
      row {
        checkBox(TouchpadGesturesBundle.message("configurable.enabled"))
          .applyToComponent { isSelected = current.enabled }
          .also { cell ->
            cell.component.addActionListener { current.enabled = cell.component.isSelected }
          }
      }
      row {
        checkBox(TouchpadGesturesBundle.message("configurable.foregroundOnly"))
          .applyToComponent { isSelected = current.foregroundOnly }
          .also { cell ->
            cell.component.addActionListener { current.foregroundOnly = cell.component.isSelected }
          }
      }
      row {
        checkBox("Record detailed diagnostics")
          .applyToComponent { isSelected = current.detailedLogging }
          .also { cell ->
            cell.component.addActionListener { current.detailedLogging = cell.component.isSelected }
          }
        label(
          "<html><font color='gray'>Keeps up to 64 recent events in memory; no data leaves this IDE.</font></html>",
        )
      }
      row(TouchpadGesturesBundle.message("configurable.minimumTravel")) {
        textField()
          .applyToComponent { text = current.minimumTravelText }
          .also { cell ->
            cell.component.document.addDocumentListener(
              SimpleDocumentListener { current.minimumTravelText = cell.component.text },
            )
          }
      }
      row(TouchpadGesturesBundle.message("configurable.directionRatio")) {
        textField()
          .applyToComponent { text = current.directionRatioText }
          .also { cell ->
            cell.component.document.addDocumentListener(
              SimpleDocumentListener { current.directionRatioText = cell.component.text },
            )
          }
      }
      row(TouchpadGesturesBundle.message("configurable.cooldown")) {
        textField()
          .applyToComponent { text = current.cooldownMsText }
          .also { cell ->
            cell.component.document.addDocumentListener(
              SimpleDocumentListener { current.cooldownMsText = cell.component.text },
            )
          }
      }
      group(TouchpadGesturesBundle.message("configurable.actions")) {
        gestureRows().forEach { (key, labelKey) ->
          row(TouchpadGesturesBundle.message(labelKey)) {
            val actionLabel = JBLabel(actionDisplayText(current.actionIds[key]))
            cell(actionLabel).resizableColumn()
            button("Choose...") {
              ActionChooserDialog(actionChoices)
                .takeIf { it.showAndGet() }
                ?.selectedAction()
                ?.let { selected ->
                  current.actionIds[key] = selected.actionId
                  current.configuredActions[key] = true
                  actionLabel.text = selected.displayText
                }
            }
            checkBox("Enabled")
              .applyToComponent { isSelected = current.enabledGestures[key] ?: true }
              .also { cell ->
                cell.component.addActionListener {
                  current.enabledGestures[key] = cell.component.isSelected
                }
              }
            button("Reset") {
              current.enabledGestures[key] = true
              current.configuredActions[key] = false
              current.actionIds[key] = defaultActionResolver.resolve(key)
              render()
            }
          }
        }
      }
      separator()
      group("Diagnostics") {
        row {
          cell(
            JBScrollPane(diagnosticsArea).apply {
              preferredSize = Dimension(680, 180)
            },
          ).resizableColumn()
        }
        row {
          button("Clear diagnostics") {
            diagnosticsArea.text = ""
          }
          label(
            "<html><font color='gray'>Diagnostics contain no source code, project paths, or network data.</font></html>",
          )
        }
      }
    }

  private fun updateStatus() {
    val diagnostics = touchpadService.diagnosticsSnapshot()
    statusLabel.text =
      when (val status = diagnostics.status) {
        TouchpadStatus.Disabled -> TouchpadGesturesBundle.message("status.disabled")
        TouchpadStatus.Starting -> TouchpadGesturesBundle.message("status.starting")
        TouchpadStatus.Running -> TouchpadGesturesBundle.message("status.running")
        is TouchpadStatus.Failed ->
          "${TouchpadGesturesBundle.message("status.failed")}: ${status.reason}"
      }
    diagnosticsArea.text = formatDiagnostics(diagnostics)
  }

  private fun formatDiagnostics(diagnostics: TouchpadDiagnosticsSnapshot): String =
    buildString {
      append("Status: ")
      append(
        when (val status = diagnostics.status) {
          TouchpadStatus.Disabled -> "disabled"
          TouchpadStatus.Starting -> "starting"
          TouchpadStatus.Running -> "running"
          is TouchpadStatus.Failed -> "failed (${status.reason})"
        },
      )
      appendLine()
      diagnostics.capabilities?.let { capabilities ->
        append("Native backend: ")
        append(capabilities.backend)
        append(" ")
        append(capabilities.nativeVersion)
        append(", Precision Touchpad=")
        append(capabilities.isPrecisionTouchpad)
        append(", three-finger=")
        append(capabilities.supportsThreeFinger)
        appendLine()
      }
      appendLine()
      appendLine("Recent gesture events:")
      if (diagnostics.recentEvents.isEmpty()) {
        appendLine("  None recorded.")
      } else {
        diagnostics.recentEvents.take(12).forEach { appendDiagnosticEvent(it) }
      }
      appendLine()
      appendLine("Last result by gesture:")
      if (diagnostics.gestureResults.isEmpty()) {
        appendLine("  No recognized gesture yet.")
      } else {
        diagnostics.gestureResults.entries.sortedBy { it.key.toString() }.forEach { (key, result) ->
          append("  ")
          append(key.fingerCount)
          append(" finger ")
          append(key.direction.name.lowercase())
          append(" -> ")
          append(result.actionId ?: "no action")
          append(": ")
          append(result.actionStatus)
          append(" (travel ")
          append("%.2f".format(result.travel))
          append(", ")
          append(result.durationMillis)
          appendLine(" ms)")
        }
      }
    }

  private fun StringBuilder.appendDiagnosticEvent(event: GestureDiagnosticEvent) {
    append("  ")
    append(TIME_FORMAT.format(Instant.ofEpochMilli(event.timestampMillis)))
    append(" ")
    append(event.eventType)
    append(" ")
    append(event.fingerCount)
    append(" finger, ")
    append(event.outcome)
    event.direction?.let {
      append(", ")
      append(it.name.lowercase())
    }
    if (event.deltaX != null && event.deltaY != null) {
      append(" (dx=")
      append("%.3f".format(event.deltaX))
      append(", dy=")
      append("%.3f".format(event.deltaY))
      append(")")
    }
    appendLine()
  }

  private fun actionDisplayText(actionId: String?): String {
    if (actionId == null) {
      return TouchpadGesturesBundle.message("configurable.unmapped")
    }
    return actionChoices.firstOrNull { it.actionId == actionId }?.displayText
      ?: "$actionId (not registered)"
  }

  private fun importConfiguration(file: java.io.File) {
    feedbackLabel.text = "Importing ${file.name}..."
    ApplicationManager.getApplication().executeOnPooledThread {
      runCatching {
        TouchpadConfigCodec.decode(Files.readString(file.toPath(), StandardCharsets.UTF_8))
      }.onSuccess { imported ->
        ApplicationManager.getApplication().invokeLater {
          if (rootPanel != null) {
            draft = MutableGestureSettings.fromSnapshot(imported)
            feedbackLabel.text = "Configuration imported. Click Apply to use it."
            render()
          }
        }
      }.onFailure { error ->
        ApplicationManager.getApplication().invokeLater {
          feedbackLabel.text = "Import failed: ${error.message ?: error.javaClass.simpleName}"
        }
      }
    }
  }

  private fun exportConfiguration(file: java.io.File) {
    val snapshot = draft?.toSnapshotOrNull()
    if (snapshot == null) {
      feedbackLabel.text = TouchpadGesturesBundle.message("configurable.error.invalidNumbers")
      return
    }
    feedbackLabel.text = "Exporting ${file.name}..."
    ApplicationManager.getApplication().executeOnPooledThread {
      runCatching {
        Files.writeString(
          file.toPath(),
          TouchpadConfigCodec.encode(snapshot),
          StandardCharsets.UTF_8,
        )
      }.onSuccess {
        ApplicationManager.getApplication().invokeLater {
          feedbackLabel.text = "Configuration exported to ${file.absolutePath}"
        }
      }.onFailure { error ->
        ApplicationManager.getApplication().invokeLater {
          feedbackLabel.text = "Export failed: ${error.message ?: error.javaClass.simpleName}"
        }
      }
    }
  }

  private fun chooseFile(save: Boolean): java.io.File? {
    val chooser =
      JFileChooser().apply {
        dialogTitle =
          if (save) {
            "Export Touchpad Gestures Configuration"
          } else {
            "Import Touchpad Gestures Configuration"
          }
        fileFilter = FileNameExtensionFilter("Touchpad Gestures configuration (*.tpg)", "tpg")
        if (save) {
          selectedFile = java.io.File("touchpad-gestures.tpg")
        }
      }
    val result = if (save) chooser.showSaveDialog(rootPanel) else chooser.showOpenDialog(rootPanel)
    if (result != JFileChooser.APPROVE_OPTION) {
      return null
    }
    val selected = chooser.selectedFile ?: return null
    return if (save && selected.extension.isEmpty()) {
      java.io.File(selected.parentFile, "${selected.name}.tpg")
    } else {
      selected
    }
  }

  private fun createDefaultDraft(
    cooldownMs: Long,
    minimumTravel: Double,
    directionRatio: Double,
  ): MutableGestureSettings {
    val bindings =
      gestureRows()
        .map { (key, _) ->
          GestureBinding(
            key = key,
            enabled = true,
            actionId = defaultActionResolver.resolve(key),
            configured = false,
          )
        }.associateBy { it.key }
    return MutableGestureSettings.fromSnapshot(
      GestureSettingsSnapshot(
        enabled = true,
        foregroundOnly = true,
        detailedLogging = false,
        cooldownMs = cooldownMs,
        minimumTravel = minimumTravel,
        directionRatio = directionRatio,
        bindings = bindings,
      ),
    )
  }

  private fun gestureRows(): List<Pair<GestureKey, String>> =
    listOf(
      GestureKey(3, GestureDirection.LEFT) to "gesture.left.three",
      GestureKey(3, GestureDirection.RIGHT) to "gesture.right.three",
      GestureKey(3, GestureDirection.UP) to "gesture.up.three",
      GestureKey(3, GestureDirection.DOWN) to "gesture.down.three",
    )

  private companion object {
    val TIME_FORMAT: DateTimeFormatter =
      DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault())
  }
}

private class MutableGestureSettings(
  var enabled: Boolean,
  var foregroundOnly: Boolean,
  var detailedLogging: Boolean,
  var minimumTravel: Double,
  var directionRatio: Double,
  var cooldownMs: Long,
  var minimumTravelText: String,
  var directionRatioText: String,
  var cooldownMsText: String,
  val enabledGestures: MutableMap<GestureKey, Boolean>,
  val actionIds: MutableMap<GestureKey, String?>,
  val configuredActions: MutableMap<GestureKey, Boolean>,
) {
  fun toSnapshotOrNull(): GestureSettingsSnapshot? {
    val parsedTravel =
      minimumTravelText.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null
    val parsedRatio =
      directionRatioText.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null
    val parsedCooldown = cooldownMsText.toLongOrNull() ?: return null
    minimumTravel = parsedTravel.coerceIn(0.0, 10.0)
    directionRatio = parsedRatio.coerceIn(1.0, 10.0)
    cooldownMs = parsedCooldown.coerceIn(0L, 5_000L)
    return GestureSettingsSnapshot(
      enabled = enabled,
      foregroundOnly = foregroundOnly,
      detailedLogging = detailedLogging,
      cooldownMs = cooldownMs,
      minimumTravel = minimumTravel,
      directionRatio = directionRatio,
      bindings =
        actionIds.mapValues { (key, actionId) ->
          GestureBinding(
            key = key,
            enabled = enabledGestures[key] ?: true,
            actionId = actionId,
            configured = configuredActions[key] ?: false,
          )
        },
    )
  }

  companion object {
    fun fromSnapshot(snapshot: GestureSettingsSnapshot): MutableGestureSettings =
      MutableGestureSettings(
        enabled = snapshot.enabled,
        foregroundOnly = snapshot.foregroundOnly,
        detailedLogging = snapshot.detailedLogging,
        minimumTravel = snapshot.minimumTravel,
        directionRatio = snapshot.directionRatio,
        cooldownMs = snapshot.cooldownMs,
        minimumTravelText = snapshot.minimumTravel.toString(),
        directionRatioText = snapshot.directionRatio.toString(),
        cooldownMsText = snapshot.cooldownMs.toString(),
        enabledGestures = snapshot.bindings.mapValuesTo(mutableMapOf()) { it.value.enabled },
        actionIds = snapshot.bindings.mapValuesTo(mutableMapOf()) { it.value.actionId },
        configuredActions = snapshot.bindings.mapValuesTo(mutableMapOf()) { it.value.configured },
      )
  }
}

private class SimpleDocumentListener(
  private val onChange: () -> Unit,
) : javax.swing.event.DocumentListener {
  override fun insertUpdate(event: DocumentEvent) = onChange()

  override fun removeUpdate(event: DocumentEvent) = onChange()

  override fun changedUpdate(event: DocumentEvent) = onChange()
}
