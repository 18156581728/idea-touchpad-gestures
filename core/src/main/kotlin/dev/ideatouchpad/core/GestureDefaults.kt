package dev.ideatouchpad.core

enum class GestureSemanticAction {
  NAVIGATE_BACK,
  NAVIGATE_FORWARD,
  HIDE_ACTIVE_TOOL_WINDOW,
  SHOW_TOOL_WINDOW_CHOOSER,
}

val defaultGestureActions: Map<GestureKey, GestureSemanticAction> =
  mapOf(
    GestureKey(3, GestureDirection.LEFT) to GestureSemanticAction.NAVIGATE_BACK,
    GestureKey(3, GestureDirection.RIGHT) to GestureSemanticAction.NAVIGATE_FORWARD,
    GestureKey(3, GestureDirection.DOWN) to GestureSemanticAction.HIDE_ACTIVE_TOOL_WINDOW,
    GestureKey(3, GestureDirection.UP) to GestureSemanticAction.SHOW_TOOL_WINDOW_CHOOSER,
  )

val actionIdCandidates: Map<GestureSemanticAction, List<String>> =
  mapOf(
    GestureSemanticAction.NAVIGATE_BACK to listOf("Back", "\$Back"),
    GestureSemanticAction.NAVIGATE_FORWARD to listOf("Forward", "\$Forward"),
    GestureSemanticAction.HIDE_ACTIVE_TOOL_WINDOW to
      listOf("HideActiveToolWindow", "HideAllWindows"),
    GestureSemanticAction.SHOW_TOOL_WINDOW_CHOOSER to
      listOf("ShowToolWindows", "ToolWindowViewModeMenu"),
  )
