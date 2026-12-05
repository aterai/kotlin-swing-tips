package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val scroll = JScrollPane(JTable(24, 3))
  scroll.verticalScrollBar.addAdjustmentListener { e ->
    (e.adjustable as? JScrollBar)?.also { updateArrowButtons(it) }
  }
  return JPanel(GridLayout(0, 2)).also {
    it.add(JScrollPane(JTable(24, 3)))
    it.add(scroll)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun updateArrowButtons(scrollBar: JScrollBar) {
  val m = scrollBar.model
  val value = m.value
  // BasicScrollBarUI adds incrButton first and decrButton second.
  // Container#getComponent(int) throws an exception instead of returning null,
  // so check the component count before accessing the arrow buttons.
  if (scrollBar.componentCount >= 2) {
    scrollBar.getComponent(0).isEnabled = value < m.maximum - m.extent
    scrollBar.getComponent(1).isEnabled = value > m.minimum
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
