package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val tabbedPane = JTabbedPane()
  tabbedPane.addTab("SpringLayout", createSpringLayoutPanel())
  tabbedPane.addTab("Custom BorderLayout", createBorderLayoutPanel())
  return JPanel(BorderLayout()).also {
    it.add(tabbedPane)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createSpringLayoutPanel(): Component {
  val leftList = createList(createListModel())
  val lsp = createScrollPane(leftList)
  val rightList = createList(DefaultListModel<String>())
  val rsp = createScrollPane(rightList)

  val box = createCenterBox(leftList, rightList)
  val layout = SpringLayout()
  val panel = JPanel(layout)
  panel.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)

  val centerConstraints = layout.getConstraints(box)
  centerConstraints.width = Spring.constant(box.preferredSize.width)
  val leftConstraints = layout.getConstraints(lsp)
  val rightConstraints = layout.getConstraints(rsp)
  val width = Spring.max(leftConstraints.width, rightConstraints.width)
  leftConstraints.width = width
  rightConstraints.width = width
  panel.add(lsp, leftConstraints)
  panel.add(box, centerConstraints)
  panel.add(rsp, rightConstraints)

  val height = layout.getConstraint(SpringLayout.HEIGHT, panel)
  leftConstraints.height = height
  rightConstraints.height = height
  centerConstraints.height = height
  centerConstraints.setConstraint(
    SpringLayout.WEST,
    leftConstraints.getConstraint(SpringLayout.EAST),
  )
  rightConstraints.setConstraint(
    SpringLayout.WEST,
    centerConstraints.getConstraint(SpringLayout.EAST),
  )
  layout.putConstraint(SpringLayout.EAST, panel, 0, SpringLayout.EAST, rsp)

  return panel
}

private fun createBorderLayoutPanel(): Component {
  val leftList = createList(createListModel())
  val lsp = createScrollPane(leftList)
  val rightList = createList(DefaultListModel<String>())
  val rsp = createScrollPane(rightList)

  val box = createCenterBox(leftList, rightList)

  val panel = JPanel(ThreeColumnLayout(0, 0))
  panel.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  panel.add(lsp, BorderLayout.WEST)
  panel.add(box, BorderLayout.CENTER)
  panel.add(rsp, BorderLayout.EAST)
  return panel
}

private fun <E> move(
  from: JList<E>,
  to: JList<E>,
) {
  val selectedValues = from.selectedValuesList
  val toModel = to.model as? DefaultListModel<E>
  if (selectedValues.isEmpty() || toModel == null) {
    return
  }
  selectedValues.forEach { toModel.addElement(it) }
  // Replacing the model is faster than removing many items one by one
  val fromModel = from.model
  val model = DefaultListModel<E>()
  for (i in 0..<fromModel.size) {
    if (!from.isSelectedIndex(i)) {
      model.addElement(fromModel.getElementAt(i))
    }
  }
  from.model = model
}

private fun createListModel(): DefaultListModel<String> {
  val model = DefaultListModel<String>()
  model.addElement("l${"o".repeat(40)}ng")
  for (i in 0..<5000) {
    model.addElement(i.toString())
  }
  return model
}

private fun <E> createList(model: ListModel<E>): JList<E> {
  val list = JList(model)
  val popup = JPopupMenu()
  popup.add("reverse").addActionListener {
    val sm = list.selectionModel
    for (i in 0..<list.model.size) {
      if (sm.isSelectedIndex(i)) {
        sm.removeSelectionInterval(i, i)
      } else {
        sm.addSelectionInterval(i, i)
      }
    }
  }
  list.componentPopupMenu = popup
  return list
}

private fun createScrollPane(view: Component): JScrollPane {
  val scroll = JScrollPane(view)
  scroll.horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
  return scroll
}

private fun createButton(title: String): JButton {
  val button = JButton(title)
  button.isFocusable = false
  button.border = BorderFactory.createEmptyBorder(2, 8, 2, 8)
  return button
}

private fun <E> createCenterBox(
  leftList: JList<E>,
  rightList: JList<E>,
): Component {
  val button1 = createButton(">")
  button1.addActionListener { move(leftList, rightList) }

  val button2 = createButton("<")
  button2.addActionListener { move(rightList, leftList) }

  val box = Box.createVerticalBox()
  box.border = BorderFactory.createEmptyBorder(0, 5, 0, 5)
  box.add(Box.createVerticalGlue())
  for (b in listOf(button1, button2)) {
    box.add(b)
    box.add(Box.createVerticalStrut(20))
  }
  box.add(Box.createVerticalGlue())
  return box
}

private class ThreeColumnLayout(
  hgap: Int,
  vgap: Int,
) : BorderLayout(hgap, vgap) {
  override fun layoutContainer(target: Container) {
    synchronized(target.treeLock) {
      val r = SwingUtilities.calculateInnerArea(target as? JComponent, null)
      var sideWidth = r.width
      getLayoutComponent(CENTER)?.also {
        val centerWidth = it.preferredSize.width
        sideWidth = maxOf(0, r.width - centerWidth - hgap * 2)
        val westWidth = sideWidth - sideWidth / 2
        it.setBounds(r.x + westWidth + hgap, r.y, centerWidth, r.height)
      }
      val eastWidth = sideWidth / 2
      getLayoutComponent(EAST)
        ?.setBounds(r.x + r.width - eastWidth, r.y, eastWidth, r.height)
      getLayoutComponent(WEST)
        ?.setBounds(r.x, r.y, sideWidth - eastWidth, r.height)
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
