package example

import java.awt.*
import javax.swing.*

private var counter = 0

fun createUI(): Component {
  val tabs = object : JTabbedPane() {
    override fun insertTab(
      title: String?,
      icon: Icon?,
      c: Component?,
      tip: String?,
      index: Int,
    ) {
      super.insertTab(title, icon, c, tip, index)
      val check = JCheckBox().also {
        it.isOpaque = false
        it.isFocusable = false
      }
      val p = JPanel(FlowLayout(FlowLayout.LEADING, 0, 0)).also {
        it.isOpaque = false
        it.add(check)
        it.add(JLabel(title, icon, LEADING))
      }
      // The index may shift if the component has already been added
      setTabComponentAt(indexOfComponent(c), p)
    }
  }
  tabs.addTab("JTree", JScrollPane(JTree()))
  tabs.addTab("JLabel", JLabel("JLabel"))

  val button = JButton("Add")
  button.addActionListener { addTab(tabs) }

  return JPanel(BorderLayout()).also {
    it.add(tabs)
    it.add(button, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
  }
}

fun addTab(tabs: JTabbedPane) {
  val c = if (counter % 2 == 0) JTree() else JLabel("Tab$counter")
  tabs.addTab("Title$counter", c)
  tabs.selectedIndex = tabs.tabCount - 1
  counter++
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
