package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val box = Box.createVerticalBox()
  box.add(Box.createVerticalStrut(5))
  val title1 = "Default ButtonGroup"
  box.add(createTitledPanel(title1, ButtonGroup()))
  box.add(Box.createVerticalStrut(5))
  val title2 = "Custom ButtonGroup(clears the selection)"
  box.add(createTitledPanel(title2, ToggleButtonGroup()))
  box.add(Box.createVerticalGlue())
  return JPanel(BorderLayout()).also {
    it.add(box)
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTitledPanel(
  title: String,
  group: ButtonGroup,
): Component {
  val p = JPanel()
  p.border = BorderFactory.createTitledBorder(title)
  listOf("aaa", "bbb", "ccc")
    .map { JToggleButton(it) }
    .forEach { button ->
      p.add(button)
      group.add(button)
    }
  return p
}

private class ToggleButtonGroup : ButtonGroup() {
  override fun setSelected(
    model: ButtonModel,
    selected: Boolean,
  ) {
    if (selected) {
      super.setSelected(model, true)
    } else if (model == selection) {
      // Clicking the selected toggle button requests deselection (selected == false),
      // which the default ButtonGroup ignores, so clear the selection of the group.
      // The nested setSelected(model, false) call from clearSelection() is a no-op
      // because the selection of the group has already been set to null.
      clearSelection()
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      // UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
      UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")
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
