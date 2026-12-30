package example

import java.awt.*
import java.awt.event.ActionListener
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseListener
import java.util.EventObject
import javax.swing.*
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreeCellEditor
import javax.swing.tree.TreeCellRenderer

fun createUI(): Component {
  val box = Box.createVerticalBox()

  val model = DefaultListModel<CheckBoxNode>()
  val list = CheckBoxList(model)

  val tree = object : JTree() {
    override fun updateUI() {
      // Keep the JTree non-editable until the renderer and editor are set, otherwise
      // BasicTreeUI creates default editors whose TreeSelectionListeners remain in it
      isEditable = false
      setCellRenderer(null)
      setCellEditor(null)
      super.updateUI()
      isRootVisible = false
      setShowsRootHandles(false)
      setCellRenderer(CheckBoxNodeRenderer())
      setCellEditor(CheckBoxNodeEditor())
      isEditable = true
    }
  }

  val p = JPanel(GridLayout(1, 3)).also {
    it.add(createTitledPanel("Box", JScrollPane(box)))
    it.add(createTitledPanel("JList", JScrollPane(list)))
    it.add(createTitledPanel("JTree", JScrollPane(tree)))
  }

  val root = DefaultMutableTreeNode("JTree")
  listOf(
    "aaa",
    "bbb bb bb",
    "ccc",
    "dd dd dd",
    "eee eee",
    "ff ff ff fff",
    "ggg ggg",
    "hhh hh",
    "ii ii",
    "jjj jjj jj jj",
  ).forEach {
    val isSelected = it.length % 2 == 0
    val c = JCheckBox(it, isSelected)
    c.alignmentX = Component.LEFT_ALIGNMENT
    box.add(c)
    model.addElement(CheckBoxNode(it, isSelected))
    root.add(DefaultMutableTreeNode(CheckBoxNode(it, isSelected)))
  }
  tree.model = DefaultTreeModel(root)

  return JPanel(BorderLayout()).also {
    it.add(JLabel("JCheckBox in ", SwingConstants.CENTER), BorderLayout.NORTH)
    it.add(p)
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

private data class CheckBoxNode(
  val text: String,
  val selected: Boolean,
) {
  override fun toString() = text
}

private class CheckBoxList(
  model: ListModel<CheckBoxNode>,
) : JList<CheckBoxNode>(model) {
  private var renderer: CheckBoxCellRenderer? = null
  private var handler: MouseListener? = null

  override fun updateUI() {
    foreground = null
    background = null
    selectionForeground = null
    selectionBackground = null
    removeMouseListener(handler)
    removeMouseListener(renderer)
    removeMouseMotionListener(renderer)
    super.updateUI()
    handler = object : MouseAdapter() {
      override fun mouseClicked(e: MouseEvent) {
        val index = locationToIndex(e.point)
        if (SwingUtilities.isLeftMouseButton(e) && index >= 0) {
          (model as? DefaultListModel<CheckBoxNode>)?.also {
            val node = it[index]
            // DefaultListModel#set(...) fires contentsChanged, so the JList is repainted
            it[index] = CheckBoxNode(node.text, !node.selected)
          }
        }
      }
    }
    addMouseListener(handler)
    renderer = CheckBoxCellRenderer()
    cellRenderer = renderer
    addMouseListener(renderer)
    addMouseMotionListener(renderer)
    putClientProperty("List.isFileList", true)
  }

  // @see SwingUtilities2.pointOutsidePrefSize(...)
  private fun pointOutsidePrefSize(p: Point): Boolean {
    val i = locationToIndex(p)
    // JList#locationToIndex(...) returns -1 if the model is empty
    if (i < 0) {
      return true
    }
    val cbn = model.getElementAt(i)
    val c = cellRenderer.getListCellRendererComponent(this, cbn, i, false, false)
    val rect = getCellBounds(i, i)
    rect.width = c.preferredSize.width
    return !rect.contains(p)
  }

  override fun processMouseEvent(e: MouseEvent) {
    // Always process these events, otherwise the selection remains adjusting and
    // the rollover remains painted when the mouse is released or exits outside the cell
    val isEndEvent = e.id == MouseEvent.MOUSE_RELEASED || e.id == MouseEvent.MOUSE_EXITED
    if (isEndEvent || !pointOutsidePrefSize(e.point)) {
      super.processMouseEvent(e)
    }
  }

  override fun processMouseMotionEvent(e: MouseEvent) {
    if (pointOutsidePrefSize(e.point)) {
      val ev = MouseEvent(
        e.component,
        MouseEvent.MOUSE_EXITED,
        e.getWhen(),
        e.modifiersEx,
        e.x,
        e.y,
        e.xOnScreen,
        e.yOnScreen,
        e.clickCount,
        e.isPopupTrigger,
        MouseEvent.NOBUTTON,
      )
      super.processMouseEvent(ev)
    } else {
      super.processMouseMotionEvent(e)
    }
  }
}

private class CheckBoxCellRenderer :
  MouseAdapter(),
  ListCellRenderer<CheckBoxNode> {
  private val checkBox = JCheckBox()
  private var rollOverRowIndex = -1

  override fun getListCellRendererComponent(
    list: JList<out CheckBoxNode>,
    value: CheckBoxNode,
    index: Int,
    isSelected: Boolean,
    cellHasFocus: Boolean,
  ): Component {
    checkBox.isOpaque = true
    if (isSelected) {
      checkBox.background = list.selectionBackground
      checkBox.foreground = list.selectionForeground
    } else {
      checkBox.background = list.background
      checkBox.foreground = list.foreground
    }
    checkBox.isSelected = value.selected
    checkBox.model.isRollover = index == rollOverRowIndex
    checkBox.text = value.text
    return checkBox
  }

  override fun mouseExited(e: MouseEvent) {
    val l = e.component
    if (l is JList<*> && rollOverRowIndex >= 0) {
      l.repaint(l.getCellBounds(rollOverRowIndex, rollOverRowIndex))
      rollOverRowIndex = -1
    }
  }

  override fun mouseMoved(e: MouseEvent) {
    (e.component as? JList<*>)?.also {
      val index = it.locationToIndex(e.point)
      if (index != rollOverRowIndex) {
        rollOverRowIndex = index
        it.repaint()
      }
    }
  }
}

private class CheckBoxNodeRenderer : TreeCellRenderer {
  private val checkBox = JCheckBox()
  private val tcr = DefaultTreeCellRenderer()

  override fun getTreeCellRendererComponent(
    tree: JTree,
    value: Any?,
    selected: Boolean,
    expanded: Boolean,
    leaf: Boolean,
    row: Int,
    hasFocus: Boolean,
  ): Component {
    if (leaf && value is DefaultMutableTreeNode) {
      checkBox.isOpaque = false
      checkBox.isSelected = (value.userObject as? CheckBoxNode)?.selected == true
      checkBox.text = value.toString()
      return checkBox
    }
    return tcr.getTreeCellRendererComponent(
      tree,
      value,
      selected,
      expanded,
      leaf,
      row,
      hasFocus,
    )
  }
}

// delegation pattern
private class CheckBoxNodeEditor :
  AbstractCellEditor(),
  TreeCellEditor {
  private val checkBox = object : JCheckBox() {
    private var handler: ActionListener? = null

    override fun updateUI() {
      removeActionListener(handler)
      super.updateUI()
      isOpaque = false
      isFocusable = false
      handler = ActionListener { stopCellEditing() }
      addActionListener(handler)
    }
  }

  override fun getTreeCellEditorComponent(
    tree: JTree,
    value: Any?,
    selected: Boolean,
    expanded: Boolean,
    leaf: Boolean,
    row: Int,
  ): Component {
    if (leaf && value is DefaultMutableTreeNode) {
      val userObject = value.userObject
      if (userObject is CheckBoxNode) {
        checkBox.isSelected = userObject.selected
      } else {
        checkBox.isSelected = false
      }
      checkBox.text = value.toString()
    }
    return checkBox
  }

  override fun getCellEditorValue() = CheckBoxNode(
    checkBox.text,
    checkBox.isSelected,
  )

  override fun isCellEditable(e: EventObject?) = e is MouseEvent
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
