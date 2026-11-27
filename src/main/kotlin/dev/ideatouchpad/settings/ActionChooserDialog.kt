package dev.ideatouchpad.settings

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.CollectionListModel
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import javax.swing.DefaultListCellRenderer
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

internal data class ActionDescriptor(
  val actionId: String,
  val text: String,
) {
  val displayText: String
    get() = "$text ($actionId)"
}

internal class ActionChooserDialog(
  private val actions: List<ActionDescriptor>,
) : DialogWrapper(true) {
  private val searchField = JBTextField()
  private val model = CollectionListModel<ActionDescriptor>()
  private val actionList =
    JBList(model).apply {
      selectionMode = ListSelectionModel.SINGLE_SELECTION
      cellRenderer = ActionRenderer()
      addMouseListener(
        object : java.awt.event.MouseAdapter() {
          override fun mouseClicked(event: java.awt.event.MouseEvent) {
            if (event.clickCount == 2 && selectedValue != null) {
              doOKAction()
            }
          }
        },
      )
    }

  init {
    title = "Select IDE Action"
    updateFilter("")
    searchField.document.addDocumentListener(
      object : DocumentListener {
        override fun insertUpdate(event: DocumentEvent) = updateFilter(searchField.text)

        override fun removeUpdate(event: DocumentEvent) = updateFilter(searchField.text)

        override fun changedUpdate(event: DocumentEvent) = updateFilter(searchField.text)
      },
    )
    init()
  }

  fun selectedAction(): ActionDescriptor? = actionList.selectedValue

  override fun createCenterPanel(): JComponent =
    JPanel(BorderLayout(0, 8)).apply {
      preferredSize = Dimension(620, 440)
      add(
        JPanel(BorderLayout(8, 0)).apply {
          add(JBLabel("Search:"), BorderLayout.WEST)
          add(searchField, BorderLayout.CENTER)
        },
        BorderLayout.NORTH,
      )
      add(JBScrollPane(actionList), BorderLayout.CENTER)
      add(
        JBLabel("Search by action name or action ID.").apply {
          foreground = JBColor.GRAY
        },
        BorderLayout.SOUTH,
      )
    }

  private fun updateFilter(query: String) {
    val normalized = query.trim().lowercase()
    val filtered =
      actions.filter { action ->
        normalized.isEmpty() ||
          action.text.lowercase().contains(normalized) ||
          action.actionId.lowercase().contains(normalized)
      }
    model.replaceAll(filtered)
    if (filtered.isNotEmpty()) {
      actionList.selectedIndex = 0
    }
  }

  private class ActionRenderer : DefaultListCellRenderer() {
    override fun getListCellRendererComponent(
      list: JList<*>?,
      value: Any?,
      index: Int,
      isSelected: Boolean,
      cellHasFocus: Boolean,
    ): Component {
      val component =
        super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus)
      if (component is JBLabel && value is ActionDescriptor) {
        component.text = value.displayText
      }
      return component
    }
  }
}

internal fun loadActionDescriptors(): List<ActionDescriptor> {
  val actionManager = ActionManager.getInstance()
  return actionManager
    .getActionIdList("")
    .mapNotNull { id ->
      val action = actionManager.getAction(id)
      if (action is AnAction) {
        ActionDescriptor(id, action.templatePresentation.text ?: id)
      } else {
        null
      }
    }.sortedBy { it.text.lowercase() }
}
