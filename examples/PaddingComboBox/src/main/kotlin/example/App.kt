package example

import java.awt.*
import javax.swing.*
import javax.swing.plaf.UIResource

private val panel = JPanel(GridBagLayout())
private val check = JCheckBox("color")

fun createUI(): Component {
  panel.border = BorderFactory.createEmptyBorder(2, 5, 2, 5)
  check.isOpaque = false
  check.addActionListener { updateComboBoxes() }
  updateComboBoxes()

  val menuBar = JMenuBar()
  menuBar.add(LookAndFeelUtils.createLookAndFeelMenu())
  menuBar.add(Box.createHorizontalStrut(2))
  menuBar.add(check)

  val scroll = JScrollPane(panel)
  scroll.border = BorderFactory.createEmptyBorder()

  return object : JPanel(BorderLayout()) {
    override fun updateUI() {
      super.updateUI()
      // Switching the LookAndFeel replaces the default editor (a UIResource) of
      // each JComboBox, so the paddings set on the editors are lost.
      // Recreate the JComboBoxes after the whole component tree has been updated.
      EventQueue.invokeLater { updateComboBoxes() }
    }
  }.also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = menuBar }
    it.add(scroll)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun updateComboBoxes() {
  layoutComboBoxPanel(panel, initComboBoxes(check.isSelected))
}

private fun layoutComboBoxPanel(
  p: JPanel,
  list: List<JComboBox<*>>,
) {
  p.removeAll()
  val c = GridBagConstraints()
  c.insets = Insets(5, 5, 5, 0)
  c.anchor = GridBagConstraints.LINE_END
  for (i in list.indices) {
    c.gridx = 0
    c.weightx = 0.0
    c.fill = GridBagConstraints.NONE
    p.add(createLabel(i), c)
    c.gridx = 1
    c.weightx = 1.0
    c.fill = GridBagConstraints.HORIZONTAL
    p.add(list[i], c)
  }
  p.revalidate()
  p.repaint()
}

private fun createComboBoxes(count: Int) = List<JComboBox<*>>(count) { createComboBox() }

private fun initComboBoxes(isColor: Boolean): List<JComboBox<*>> {
  val list = createComboBoxes(7)

  list[0].also {
    it.isEditable = false
    it.toolTipText = "cb.isEditable = false"
  }

  list[1].also { combo ->
    combo.isEditable = true
    (combo.editor.editorComponent as? JTextField)?.also {
      val outside = it.border
      val inside = getPaddingBorder(isColor)
      it.border = BorderFactory.createCompoundBorder(outside, inside)
    }
    combo.toolTipText = "ed.border = BorderFactory.createCompoundBorder(ed.border, pad)"
  }

  list[2].also { combo ->
    combo.isEditable = true
    (combo.editor.editorComponent as? JTextField)?.also {
      it.border = getPaddingBorder(isColor)
    }
    combo.toolTipText = "ed.border = pad"
  }

  list[3].also { combo ->
    combo.isEditable = true
    (combo.editor.editorComponent as? JTextField)?.also {
      val insets = it.insets
      it.margin = Insets(insets.top, insets.left + 5, insets.bottom, insets.right)
    }
    combo.toolTipText = "i = ed.insets; ed.margin = Insets(i.top, i.left + 5, ...)"
  }

  list[4].also { combo ->
    combo.isEditable = true
    (combo.editor.editorComponent as? JTextField)?.also {
      val margin = it.margin
      it.margin = Insets(margin.top, margin.left + 5, margin.bottom, margin.right)
    }
    combo.toolTipText = "m = ed.margin; ed.margin = Insets(m.top, m.left + 5, ...)"
  }

  list[5].also {
    it.isEditable = true
    val outside = it.border
    val inside = getPaddingBorder(isColor)
    it.border = BorderFactory.createCompoundBorder(outside, inside)
    it.toolTipText = "cb.border = BorderFactory.createCompoundBorder(cb.border, pad)"
  }

  list[6].also {
    it.isEditable = true
    val outside = getPaddingBorder(isColor)
    val inside = it.border
    it.border = BorderFactory.createCompoundBorder(outside, inside)
    it.toolTipText = "cb.border = BorderFactory.createCompoundBorder(pad, cb.border)"
  }

  if (isColor) {
    updateBackground(list)
  }
  return list
}

private fun updateBackground(list: List<JComboBox<*>>) {
  val c = Color(.8f, 1f, .8f)
  for (cb in list) {
    cb.isOpaque = true
    cb.background = c
    (cb.editor.editorComponent as? JTextField)?.also {
      it.isOpaque = true
      it.background = c
    }
  }
}

private fun createLabel(num: Int) = JLabel("$num:")

private fun getPaddingBorder(isColor: Boolean) = if (isColor) {
  BorderFactory.createMatteBorder(0, 5, 0, 0, Color(1f, .8f, .8f, .5f))
} else {
  BorderFactory.createEmptyBorder(0, 5, 0, 0)
}

private fun createComboBox(): JComboBox<String> {
  val model = DefaultComboBoxModel<String>().also {
    it.addElement("11111111111111111111111111111")
    it.addElement("222222222222")
    it.addElement("3333333333")
    it.addElement("444444")
    it.addElement("555")
  }
  return object : JComboBox<String>(model) {
    override fun updateUI() {
      // A border that is not a UIResource (e.g. a CompoundBorder wrapping
      // the SynthBorder of NimbusLookAndFeel) is not replaced by the new UI.
      if (border !is UIResource) {
        border = null
      }
      setRenderer(null)
      super.updateUI()
      val renderer = getRenderer()
      setRenderer { list, value, index, isSelected, cellHasFocus ->
        renderer
          .getListCellRendererComponent(
            list,
            value,
            index,
            isSelected,
            cellHasFocus,
          ).also {
            (it as? JComponent)?.border = getPaddingBorder(false)
          }
      }
    }
  }
}

private object LookAndFeelUtils {
  private var lookAndFeel = UIManager.getLookAndFeel().javaClass.name

  fun createLookAndFeelMenu(): JMenu {
    val menu = JMenu("LookAndFeel")
    val buttonGroup = ButtonGroup()
    for (info in UIManager.getInstalledLookAndFeels()) {
      val b = JRadioButtonMenuItem(info.name, info.className == lookAndFeel)
      initLookAndFeelAction(info, b)
      menu.add(b)
      buttonGroup.add(b)
    }
    return menu
  }

  fun initLookAndFeelAction(
    info: UIManager.LookAndFeelInfo,
    b: AbstractButton,
  ) {
    val cmd = info.className
    b.text = info.name
    b.actionCommand = cmd
    b.hideActionText = true
    b.addActionListener { setLookAndFeel(cmd) }
  }

  @Throws(
    ClassNotFoundException::class,
    InstantiationException::class,
    IllegalAccessException::class,
    UnsupportedLookAndFeelException::class,
  )
  private fun setLookAndFeel(newLookAndFeel: String) {
    val oldLookAndFeel = lookAndFeel
    if (oldLookAndFeel != newLookAndFeel) {
      UIManager.setLookAndFeel(newLookAndFeel)
      lookAndFeel = newLookAndFeel
      updateLookAndFeel()
    }
  }

  private fun updateLookAndFeel() {
    for (window in Window.getWindows()) {
      SwingUtilities.updateComponentTreeUI(window)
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
