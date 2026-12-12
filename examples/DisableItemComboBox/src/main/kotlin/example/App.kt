package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import javax.swing.*

fun createUI(): Component {
  val field = JTextField("1, 2, 5")
  val combo = DisableItemComboBox(createModel()).also {
    it.setDisabledIndices(parseIndices(field))
  }
  val button = JButton("init").also {
    it.addActionListener {
      combo.setDisabledIndices(parseIndices(field))
    }
  }
  val box = Box.createHorizontalBox().also {
    it.add(JLabel("Disabled Item Index:"))
    it.add(field)
    it.add(Box.createHorizontalStrut(2))
    it.add(button)
  }
  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.SOUTH)
    it.add(combo, BorderLayout.NORTH)
    it.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel() = DefaultComboBoxModel<String>().also {
  it.addElement("0000000000000")
  it.addElement("111111")
  it.addElement("222222222222")
  it.addElement("33")
  it.addElement("4444444444444444")
  it.addElement("555555555555555555555555")
  it.addElement("6666666666")
}

private fun parseIndices(field: JTextField) = runCatching {
  field.text
    .split(",")
    .map { it.trim() }
    .filterNot { it.isEmpty() }
    .map { it.toInt() }
    .toSet()
}.onFailure {
  Toolkit.getDefaultToolkit().beep()
  val p = field.rootPane
  val msg = "invalid value.\n${it.message}"
  JOptionPane.showMessageDialog(p, msg, "Error", JOptionPane.ERROR_MESSAGE)
}.getOrElse {
  emptySet()
}

private class DisableItemComboBox<E>(
  model: ComboBoxModel<E>,
) : JComboBox<E>(model) {
  private val disabledIndices = mutableSetOf<Int>()
  private var selectionRejected = false

  init {
    initActions()
  }

  override fun updateUI() {
    setRenderer(null)
    super.updateUI()
    val r = getRenderer()
    setRenderer { list, value, index, isSelected, cellHasFocus ->
      val enabled = isEnabledIndex(index)
      val c = r.getListCellRendererComponent(
        list,
        value,
        index,
        enabled && isSelected,
        enabled && cellHasFocus,
      )
      c.isEnabled = enabled
      c
    }
  }

  // The maps owned by the component survive a LookAndFeel change,
  // so the key bindings need to be registered only once.
  private fun initActions() {
    val selectPrev = "selectPrevious3"
    val selectNext = "selectNext3"
    val am = actionMap
    am.put(selectPrev, createSelectAction(-1))
    am.put(selectNext, createSelectAction(1))
    val im = inputMap
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), selectPrev)
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_KP_UP, 0), selectPrev)
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), selectNext)
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_KP_DOWN, 0), selectNext)
  }

  // Select the nearest enabled item in the direction of the step (-1 or 1)
  private fun createSelectAction(step: Int) = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      var i = selectedIndex + step
      while (i in 0..<itemCount && !isEnabledIndex(i)) {
        i += step
      }
      if (i in 0..<itemCount) {
        selectedIndex = i
      }
    }
  }

  override fun setPopupVisible(v: Boolean) {
    if (v || !selectionRejected) {
      super.setPopupVisible(v)
    }
  }

  override fun setSelectedIndex(index: Int) {
    if (isEnabledIndex(index)) {
      super.setSelectedIndex(index)
    } else {
      rejectSelection()
    }
  }

  // The Enter key selects the item highlighted in the popup
  // via setSelectedItem(...) instead of setSelectedIndex(...).
  override fun setSelectedItem(item: Any?) {
    if (isEnabledIndex(indexOf(item))) {
      super.setSelectedItem(item)
    } else {
      rejectSelection()
    }
  }

  // Keep the popup open only during the current event. Otherwise, a selection
  // rejected without closing the popup (e.g. by the End key) would cause
  // a later, unrelated request to close the popup to be ignored.
  private fun rejectSelection() {
    selectionRejected = true
    EventQueue.invokeLater { selectionRejected = false }
  }

  private fun indexOf(item: Any?) =
    (0..<itemCount).firstOrNull { getItemAt(it) == item } ?: -1

  fun isEnabledIndex(index: Int) = !disabledIndices.contains(index)

  fun setDisabledIndices(indices: Set<Int>) {
    disabledIndices.clear()
    disabledIndices.addAll(indices)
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
