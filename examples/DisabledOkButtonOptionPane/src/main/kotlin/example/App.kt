package example

import java.awt.*
import java.awt.event.HierarchyEvent
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

fun createUI(): Component {
  val log = JTextArea()
  val p = JPanel(GridLayout(1, 2, 5, 5))
  p.add(createTitledPanel("Default", createDefaultButton(log)))
  p.add(createTitledPanel("Disabled OK button", createDisabledOkButton(log)))
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTitledPanel(
  title: String,
  c: Component,
): Component {
  val p = JPanel(BorderLayout())
  p.border = BorderFactory.createTitledBorder(title)
  p.add(c)
  return p
}

private fun createDefaultButton(log: JTextArea): JButton {
  val field = JTextField()
  val button = JButton("show")
  button.addActionListener {
    val ret = JOptionPane.showConfirmDialog(
      log.rootPane,
      field,
      "Input text",
      JOptionPane.OK_CANCEL_OPTION,
      JOptionPane.PLAIN_MESSAGE,
    )
    if (ret == JOptionPane.OK_OPTION) {
      log.text = field.text
    }
  }
  return button
}

private fun createDisabledOkButton(log: JTextArea): JButton {
  val field = JTextField()
  val label = JLabel(" ")
  label.foreground = Color.RED
  val panel = JPanel(GridLayout(2, 1))
  panel.add(field)
  panel.add(label)
  val enabledBorder = field.border
  val i = enabledBorder.getBorderInsets(field)
  val disabledBorder = BorderFactory.createCompoundBorder(
    BorderFactory.createLineBorder(Color.RED),
    BorderFactory.createEmptyBorder(
      i.top - 1,
      i.left - 1,
      i.bottom - 1,
      i.right - 1,
    ),
  )
  val disabledMessage = "Text is required to create ..."
  val verifier = {
    val verified = field.text.isNotEmpty()
    field.border = if (verified) enabledBorder else disabledBorder
    label.text = if (verified) " " else disabledMessage
    // The root pane is null until the field is added to the dialog
    field.rootPane?.defaultButton?.isEnabled = verified
  }
  verifier()
  // The OK button becomes the default button when the dialog is created,
  // so it can be disabled here every time the dialog is shown
  field.addHierarchyListener { e ->
    val c = e.component
    val b = e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L
    if (b && c.isShowing) {
      EventQueue.invokeLater {
        c.requestFocusInWindow()
        verifier()
      }
    }
  }
  val dl = object : DocumentListener {
    override fun insertUpdate(e: DocumentEvent) {
      verifier()
    }

    override fun removeUpdate(e: DocumentEvent) {
      verifier()
    }

    override fun changedUpdate(e: DocumentEvent) {
      verifier()
    }
  }
  field.document.addDocumentListener(dl)

  val button = JButton("show")
  button.addActionListener {
    val ret = JOptionPane.showConfirmDialog(
      log.rootPane,
      panel,
      "Input text",
      JOptionPane.OK_CANCEL_OPTION,
      JOptionPane.PLAIN_MESSAGE,
    )
    if (ret == JOptionPane.OK_OPTION) {
      log.text = field.text
    }
  }
  return button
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
