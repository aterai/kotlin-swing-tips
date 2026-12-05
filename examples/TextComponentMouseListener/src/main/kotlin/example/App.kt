package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.Timer
import javax.swing.text.DefaultEditorKit
import javax.swing.text.JTextComponent

fun createUI(): Component {
  val textArea = createTextArea()
  val handler = TextComponentMouseHandler(textArea)
  textArea.addMouseListener(handler)
  textArea.addMouseMotionListener(handler)

  val c1 = createTitledPanel("Default", createTextArea())
  val c2 = createTitledPanel("MouseListener", textArea)
  val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, c1, c2)
  split.resizeWeight = .5

  return JPanel(BorderLayout()).also {
    it.add(split)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTextArea(): JTextComponent {
  val txt = """
    AAA BBB CCC
    AAa bbb cCC aa1111111111111111 bb2 cc3
    aa bb cc
    11 22 33
  """.trimIndent()
  val textArea = JTextArea(txt)
  textArea.lineWrap = true
  textArea.componentPopupMenu = TextFieldPopupMenu()
  return textArea
}

private fun createTitledPanel(
  title: String,
  c: Component,
): Component {
  val p = JPanel(BorderLayout())
  p.add(JLabel(title), BorderLayout.NORTH)
  p.add(JScrollPane(c))
  return p
}

private class TextComponentMouseHandler(
  textArea: JTextComponent,
) : MouseAdapter() {
  private val holdTimer = Timer(1000, null)

  // Only accessed on the EDT (mouse events and Swing Timer), so no synchronization is needed
  private var selectionLevel = 0

  init {
    holdTimer.initialDelay = 500
    holdTimer.addActionListener { expandSelection(textArea) }
  }

  private fun expandSelection(textArea: JTextComponent) {
    if (selectionLevel < SELECT_ACTIONS.size) {
      val cmd = SELECT_ACTIONS[selectionLevel]
      selectionLevel++
      // Use the text component as the event source so that TextAction#getTextComponent(...)
      // does not fall back to the focused component
      val ev = ActionEvent(textArea, ActionEvent.ACTION_PERFORMED, cmd)
      textArea.actionMap[cmd].actionPerformed(ev)
    } else {
      stopHoldTimer()
    }
  }

  private fun stopHoldTimer() {
    holdTimer.stop()
    selectionLevel = 0
  }

  override fun mousePressed(e: MouseEvent) {
    val textArea = e.component as? JTextComponent ?: return
    val isSingleClick = e.clickCount == 1
    if (isSingleClick) {
      if (!textArea.hasFocus()) {
        textArea.requestFocusInWindow()
      }
      if (textArea.selectedText == null) {
        // Java 9: val pos = textArea.viewToModel2D(e.point)
        val pos = textArea.viewToModel(e.point)
        textArea.caretPosition = pos
      }
      if (SwingUtilities.isLeftMouseButton(e)) {
        holdTimer.start()
      }
    }
  }

  override fun mouseReleased(e: MouseEvent) {
    stopHoldTimer()
  }

  override fun mouseDragged(e: MouseEvent) {
    stopHoldTimer()
  }

  companion object {
    private val SELECT_ACTIONS = listOf(
      DefaultEditorKit.selectWordAction,
      DefaultEditorKit.selectLineAction,
      DefaultEditorKit.selectParagraphAction,
      DefaultEditorKit.selectAllAction,
    )
  }
}

private class TextFieldPopupMenu : JPopupMenu() {
  init {
    add(DefaultEditorKit.CutAction())
    add(DefaultEditorKit.CopyAction())
    add(DefaultEditorKit.PasteAction())
    add("delete").addActionListener {
      (invoker as? JTextComponent)?.replaceSelection(null)
    }
  }

  override fun show(
    c: Component?,
    x: Int,
    y: Int,
  ) {
    if (c is JTextComponent) {
      val hasSelectedText = c.selectedText == null
      for (menuElement in subElements) {
        val m = menuElement.component
        if (m is JMenuItem && m.action is DefaultEditorKit.PasteAction) {
          continue
        }
        m.isEnabled = hasSelectedText
      }
      super.show(c, x, y)
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    }.onFailure {
      it.printStackTrace()
      Toolkit.getDefaultToolkit().beep()
    }
    JFrame().apply {
      defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
      contentPane.add(createUI())
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
