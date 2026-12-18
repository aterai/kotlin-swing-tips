package example

import java.awt.*
import java.awt.event.ActionListener
import javax.swing.*
import javax.swing.event.AncestorEvent
import javax.swing.event.AncestorListener
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.MutableTreeNode
import javax.swing.tree.TreePath
import javax.swing.tree.TreeSelectionModel
import kotlin.math.max
import kotlin.math.min

fun createUI(): Component {
  val tree = JTree()
  val sm = tree.getSelectionModel()
  sm.selectionMode = TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION
  val popup = TreePopupMenu()
  tree.setComponentPopupMenu(popup)
  return JPanel(BorderLayout(2, 2)).also {
    it.add(JScrollPane(tree))
    it.preferredSize = Dimension(320, 240)
  }
}

private class TreePopupMenu : JPopupMenu() {
  private val field = object : JTextField(24) {
    private var listener: AncestorListener? = null

    override fun updateUI() {
      removeAncestorListener(listener)
      super.updateUI()
      listener = FocusAncestorListener()
      addAncestorListener(listener)
    }
  }

  // Menu items that act on the node under the mouse cursor
  private val nodeItems = mutableListOf<JMenuItem>()
  private var path: TreePath? = null

  init {
    add("getCommonParent").addActionListener { showCommonParent() }
    addSeparator()
    addNodeItem("add") { addNode() }
    addNodeItem("add & reload") { addAndReload() }
    addNodeItem("edit") { editNode() }
    addSeparator()
    addNodeItem("remove") { removeNode() }
  }

  private fun addNodeItem(text: String, listener: ActionListener) {
    val item = add(text)
    item.addActionListener(listener)
    nodeItems.add(item)
  }

  private fun showCommonParent() {
    val tree = getInvoker() as? JTree
    tree
      ?.selectionPaths
      ?.takeIf { it.size > 1 }
      ?.let { findCommonParent(it) }
      ?.also {
        val node = it.lastPathComponent
        val title = "common parent"
        JOptionPane.showMessageDialog(
          tree,
          node,
          title,
          JOptionPane.INFORMATION_MESSAGE,
        )
      }
  }

  private fun addNode() {
    val tree = getInvoker() as? JTree
    val model = tree?.model as? DefaultTreeModel
    val parent = path?.lastPathComponent as? MutableTreeNode ?: return
    val child = DefaultMutableTreeNode("New node")
    model?.insertNodeInto(child, parent, parent.childCount)
    tree?.scrollPathToVisible(TreePath(child.path))
  }

  private fun addAndReload() {
    val tree = getInvoker() as? JTree
    val model = tree?.model as? DefaultTreeModel
    val parent = path?.lastPathComponent as? DefaultMutableTreeNode ?: return
    val child = DefaultMutableTreeNode("New node")
    parent.add(child)
    model?.reload(parent)
    tree?.scrollPathToVisible(TreePath(child.path))
  }

  private fun editNode() {
    val node = path?.lastPathComponent
    if (node !is DefaultMutableTreeNode) {
      return
    }
    field.text = node.userObject?.toString().orEmpty()
    val tree = getInvoker() as? JTree
    val ret = JOptionPane.showConfirmDialog(
      tree,
      field,
      "edit",
      JOptionPane.OK_CANCEL_OPTION,
    )
    if (ret == JOptionPane.OK_OPTION) {
      tree?.model?.valueForPathChanged(path, field.getText())
    }
  }

  private fun removeNode() {
    val node = path?.lastPathComponent as? DefaultMutableTreeNode
    if (node != null && !node.isRoot) {
      val tree = getInvoker() as? JTree
      val model = tree?.model as? DefaultTreeModel
      model?.removeNodeFromParent(node)
    }
  }

  override fun show(c: Component?, x: Int, y: Int) {
    if (c is JTree) {
      path = c.getPathForLocation(x, y)
      // Disable the node actions when the popup is opened on an empty area
      val hasPath = path != null
      nodeItems.forEach { it.isEnabled = hasPath }
      super.show(c, x, y)
    }
  }
}

private class FocusAncestorListener : AncestorListener {
  override fun ancestorAdded(e: AncestorEvent) {
    e.component.requestFocusInWindow()
  }

  override fun ancestorMoved(e: AncestorEvent?) {
    // not needed
  }

  override fun ancestorRemoved(e: AncestorEvent?) {
    // not needed
  }
}

fun findCommonParent(paths: Array<TreePath>) = paths
  .map { it.getPath() }
  .reduce { path1, path2 -> getCommonPath(path1, path2) }
  .let { TreePath(it) }

fun <T> getCommonPath(path1: Array<T>, path2: Array<T>): Array<T?> {
  val min = min(path1.size, path2.size)
  var len = 0
  // Count the length of the common prefix from the root node
  while (len < min && path1[len] == path2[len]) {
    len++
  }
  // Paths in the same JTree always share the root node
  return path1.copyOf(max(len, 1))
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
