package example

import java.awt.*
import java.util.EventObject
import javax.swing.*
import javax.swing.event.TreeSelectionListener
import javax.swing.tree.DefaultTreeCellEditor
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.TreeNode

fun createUI(): Component {
  val tree1 = JTree()
  tree1.isEditable = true
  // DefaultTreeCellEditor registers itself as a TreeSelectionListener of the JTree,
  // so remove the previous one whenever the cell editor is replaced
  tree1.addPropertyChangeListener(JTree.CELL_EDITOR_PROPERTY) { e ->
    (e.oldValue as? TreeSelectionListener)?.also {
      tree1.removeTreeSelectionListener(it)
    }
  }

  val tree2 = object : JTree() {
    override fun updateUI() {
      // BasicTreeUI does not remove its CellEditorListener from a custom cell editor
      // when it is uninstalled, so make the JTree non-editable while the UI is replaced
      val editable = isEditable
      isEditable = false
      super.updateUI()
      isEditable = editable
    }
  }
  (tree2.cellRenderer as? DefaultTreeCellRenderer)?.also {
    tree2.cellEditor = LeafTreeCellEditor(tree2, it)
  }
  tree2.isEditable = true

  return JPanel(GridLayout(1, 2)).also {
    it.add(createTitledPanel("DefaultTreeCellEditor", JScrollPane(tree1)))
    it.add(createTitledPanel("LeafTreeCellEditor", JScrollPane(tree2)))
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

private class LeafTreeCellEditor(
  tree: JTree,
  renderer: DefaultTreeCellRenderer,
) : DefaultTreeCellEditor(tree, renderer) {
  override fun isCellEditable(e: EventObject?): Boolean {
    // When multiple nodes are selected, the F2 key edits the lead node, but
    // JTree#getLastSelectedPathComponent() returns the first selected node
    val node = tree.leadSelectionPath?.lastPathComponent
    return super.isCellEditable(e) && node is TreeNode && node.isLeaf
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
