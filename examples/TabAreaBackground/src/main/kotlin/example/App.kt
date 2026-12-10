package example

import java.awt.*
import java.awt.event.ItemEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*

fun createUI(): Component {
  // mutableMapOf keeps the insertion order for the JComboBox items
  val map = mutableMapOf<String, Color>()
  map["TabbedPane.darkShadow"] = Color.GRAY
  map["TabbedPane.light"] = Color.GRAY
  map["TabbedPane.tabAreaBackground"] = Color.GRAY
  map["TabbedPane.unselectedBackground"] = Color.GRAY
  map["TabbedPane.shadow"] = Color.GRAY
  map["TabbedPane.highlight"] = Color.GRAY
  map["TabbedPane.focus"] = Color.WHITE
  map["TabbedPane.contentAreaColor"] = Color.WHITE
  map["TabbedPane.selected"] = Color.WHITE
  map["TabbedPane.selectHighlight"] = Color.WHITE
  // Maybe "TabbedPane.borderHightlightColor" is a typo,
  // but this is defined in MetalTabbedPaneUI
  map["TabbedPane.borderHightlightColor"] = Color.WHITE
  map.forEach { (key, value) ->
    UIManager.put(key, value)
  }

  val c = GridBagConstraints()
  c.anchor = GridBagConstraints.LINE_START
  c.gridx = GridBagConstraints.REMAINDER

  val combo = createComboBox(map)
  val opaque = JCheckBox("JTabbedPane#setOpaque", true)

  val p = JPanel(GridBagLayout())
  p.add(opaque, c)
  p.add(combo, c)

  val tabs = createTabbedPane()
  opaque.addActionListener {
    tabs.isOpaque = opaque.isSelected
    tabs.repaint()
  }
  combo.addItemListener { e ->
    if (e.stateChange == ItemEvent.SELECTED) {
      highlightColorKey(map, e.item.toString())
      tabs.updateUI()
    }
  }
  tabs.addTab("JTree", JScrollPane(JTree()))
  tabs.addTab("JTextArea", JScrollPane(JTextArea()))
  tabs.addTab("JButton", JButton("button"))
  tabs.addTab("JPanel", p)
  tabs.setMnemonicAt(0, KeyEvent.VK_T)
  tabs.setMnemonicAt(1, KeyEvent.VK_A)
  tabs.setMnemonicAt(2, KeyEvent.VK_B)
  tabs.setMnemonicAt(3, KeyEvent.VK_P)
  // The ChangeListener is fired only when the first tab is added,
  // so update the foreground colors of all tabs here
  updateTabColor(tabs, tabs.selectedIndex, -1)
  tabs.preferredSize = Dimension(320, 240)
  return tabs
}

private fun highlightColorKey(
  map: Map<String, Color>,
  key: String,
) {
  // Restore the default colors, then highlight only the selected key
  map.forEach { (k, v) ->
    UIManager.put(k, v)
  }
  if (key in map) {
    UIManager.put(key, Color.GREEN)
  }
}

private fun createTabbedPane(): JTabbedPane {
  val tabs = JTabbedPane()
  tabs.isOpaque = true
  tabs.addChangeListener { updateTabColor(tabs, tabs.selectedIndex, -1) }
  val handler = object : MouseAdapter() {
    override fun mouseMoved(e: MouseEvent) {
      updateTabColor(tabs, tabs.selectedIndex, tabs.indexAtLocation(e.x, e.y))
    }

    override fun mouseExited(e: MouseEvent) {
      // Clear the rollover color when the mouse cursor leaves the JTabbedPane
      updateTabColor(tabs, tabs.selectedIndex, -1)
    }
  }
  tabs.addMouseListener(handler)
  tabs.addMouseMotionListener(handler)
  return tabs
}

private fun updateTabColor(
  tabs: JTabbedPane,
  selectedIndex: Int,
  rolloverIndex: Int,
) {
  for (i in 0..<tabs.tabCount) {
    tabs.setForegroundAt(i, getTabForeground(i, selectedIndex, rolloverIndex))
  }
}

private fun getTabForeground(
  index: Int,
  selectedIndex: Int,
  rolloverIndex: Int,
) = when (index) {
  selectedIndex -> Color.BLACK
  rolloverIndex -> Color.ORANGE
  else -> Color.WHITE
}

private fun createComboBox(map: Map<String, Color>): JComboBox<String> {
  val model = DefaultComboBoxModel<String>()
  model.addElement("gray-white")
  map.forEach { (key, _) ->
    model.addElement(key)
  }
  return JComboBox(model)
}

fun main() {
  EventQueue.invokeLater {
    JFrame().apply {
      defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
      contentPane.add(createUI())
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
