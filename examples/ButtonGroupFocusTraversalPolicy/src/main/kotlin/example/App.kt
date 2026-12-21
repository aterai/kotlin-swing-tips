package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val box = Box.createVerticalBox()
  box.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  box.add(JTextField("Another focusable component"))
  box.add(Box.createVerticalStrut(5))

  val bg1 = ButtonGroup()
  box.add(createButtonGroupPanel("Default", bg1))
  box.add(Box.createVerticalStrut(5))

  val bg2 = ButtonGroup()
  val buttons = createButtonGroupPanel("FocusTraversalPolicy", bg2)
  buttons.isFocusTraversalPolicyProvider = true
  buttons.focusTraversalPolicy = object : LayoutFocusTraversalPolicy() {
    override fun getDefaultComponent(focusCycleRoot: Container): Component {
      val selection = bg2.selection
      // Return the selected JRadioButton if it can receive the focus,
      // otherwise fall back to the default component of the layout.
      return focusCycleRoot.components.firstOrNull {
        it is AbstractButton && it.model == selection && accept(it)
      } ?: super.getDefaultComponent(focusCycleRoot)
    }
  }
  box.add(buttons)
  box.add(Box.createVerticalStrut(5))

  val clear = JButton("clear selection")
  clear.addActionListener {
    bg1.clearSelection()
    bg2.clearSelection()
  }

  val footer = Box.createHorizontalBox()
  footer.add(Box.createHorizontalGlue())
  footer.add(clear)
  box.add(footer)

  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createButtonGroupPanel(
  title: String,
  bg: ButtonGroup,
): Container {
  val p = JPanel()
  listOf("aaa", "bbb", "ccc", "ddd", "eee").forEach { text ->
    val radio = JRadioButton(text, "ccc" == text)
    bg.add(radio)
    p.add(radio)
  }
  p.border = BorderFactory.createTitledBorder(title)
  return p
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
