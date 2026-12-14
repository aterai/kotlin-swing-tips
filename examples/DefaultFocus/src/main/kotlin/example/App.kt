package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val ta = JTextArea("JTextArea")
  ta.isEditable = false

  val field = JTextField()
  val eastButton = JButton("EAST")

  val p = JPanel(BorderLayout(5, 5))
  p.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  p.add(JButton("NORTH"), BorderLayout.NORTH)
  p.add(JButton("SOUTH"), BorderLayout.SOUTH)
  p.add(JButton("WEST"), BorderLayout.WEST)
  p.add(eastButton, BorderLayout.EAST)
  p.add(field)
  // The field is not displayable yet, so calling field.requestFocusInWindow() here has no effect.
  // Run it after the frame has been packed and shown in main()
  EventQueue.invokeLater {
    field.requestFocusInWindow()
    p.rootPane.defaultButton = eastButton
  }
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(ta))
    it.preferredSize = Dimension(320, 240)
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
