package example

import java.awt.*
import java.awt.event.ActionEvent
import javax.swing.*

private val disabledIndexSet = mutableSetOf<Int>()
private val field = JTextField("1, 2, 5")

private fun updateDisabledIndexSet() {
  runCatching {
    // Parse the whole text first so that the current set is kept if it is invalid
    field.text
      .split(",")
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .map { it.toInt() }
      .toSet()
  }.onSuccess {
    disabledIndexSet.clear()
    disabledIndexSet.addAll(it)
  }.onFailure {
    UIManager.getLookAndFeel().provideErrorFeedback(field)
    val msg = "invalid value.\n" + it.message
    JOptionPane.showMessageDialog(field, msg, "Error", JOptionPane.ERROR_MESSAGE)
  }
}

fun createList(disabledIndexSet: Set<Int>): JList<String> {
  val model = DefaultListModel<String>()
  model.addElement("11111111111")
  model.addElement("222222222222222222")
  model.addElement("3333333333333")
  model.addElement("4444444444")
  model.addElement("5555555555555555")
  model.addElement("6666666666666")
  model.addElement("777777")

  val list = object : JList<String>(model) {
    override fun updateUI() {
      cellRenderer = null
      super.updateUI()
      val renderer = cellRenderer
      setCellRenderer { list, value, index, isSelected, cellHasFocus ->
        if (disabledIndexSet.contains(index)) {
          renderer
            .getListCellRendererComponent(
              list,
              value,
              index,
              false,
              false,
            )?.also {
              it.isEnabled = false
            }
        } else {
          renderer.getListCellRendererComponent(
            list,
            value,
            index,
            isSelected,
            cellHasFocus,
          )
        }
      }
    }
  }
  list.selectionModel = DisabledItemSelectionModel(disabledIndexSet)
  return list
}

private fun selectAndScroll(list: JList<*>, index: Int) {
  list.selectedIndex = index
  list.ensureIndexIsVisible(index)
}

fun createUI(): Component {
  updateDisabledIndexSet()
  val list = createList(disabledIndexSet)

  val am = list.actionMap
  val a1 = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      // Start from the lead index because it is kept even if a disabled item is clicked
      for (i in list.leadSelectionIndex + 1..<list.model.size) {
        if (!disabledIndexSet.contains(i)) {
          selectAndScroll(list, i)
          break
        }
      }
    }
  }
  am.put("selectNextRow", a1)

  val a2 = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      for (i in list.leadSelectionIndex - 1 downTo 0) {
        if (!disabledIndexSet.contains(i)) {
          selectAndScroll(list, i)
          break
        }
      }
    }
  }
  am.put("selectPreviousRow", a2)

  val button = JButton("init")
  button.addActionListener {
    updateDisabledIndexSet()
    list.repaint()
  }

  val box = Box.createHorizontalBox()
  box.add(JLabel("Disabled Item Index:"))
  box.add(field)
  box.add(Box.createHorizontalStrut(2))
  box.add(button)

  val p = JPanel(BorderLayout(5, 5))
  p.add(JScrollPane(list))
  p.add(box, BorderLayout.NORTH)
  p.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
  p.preferredSize = Dimension(320, 240)
  return p
}

// Hides disabled items from the selection, no matter how they were selected
// (mouse click, Shift+Down, Ctrl+A, Home, End, ...)
private class DisabledItemSelectionModel(
  private val disabledIndexSet: Set<Int>,
) : DefaultListSelectionModel() {
  override fun isSelectedIndex(index: Int) =
    !disabledIndexSet.contains(index) && super.isSelectedIndex(index)

  override fun getMinSelectionIndex() = selectedIndices().firstOrNull() ?: -1

  override fun getMaxSelectionIndex() = selectedIndices().lastOrNull() ?: -1

  override fun isSelectionEmpty() = minSelectionIndex < 0

  // super.getMinSelectionIndex() calls isSelectionEmpty(), so using it here causes recursion
  private fun selectedIndices() =
    (0..super.getMaxSelectionIndex()).asSequence().filter { isSelectedIndex(it) }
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
