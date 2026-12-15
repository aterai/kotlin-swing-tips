package example

import java.awt.*
import java.awt.event.ActionListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.*
import javax.swing.Timer
import javax.swing.event.TreeExpansionEvent
import javax.swing.event.TreeWillExpandListener
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.ExpandVetoException
import javax.swing.tree.TreeModel
import javax.swing.tree.TreeNode
import javax.swing.tree.TreePath

private const val START_HEIGHT = 8
private const val END_HEIGHT = 16
private const val DELAY = 10

fun createUI(): Component {
  val tree = object : JTree() {
    override fun updateUI() {
      super.updateUI()
      setRowHeight(-1)
      setCellRenderer(HeightTreeCellRenderer())
    }
  }
  val model = tree.model
  (model.root as? DefaultMutableTreeNode)
    ?.breadthFirstEnumeration()
    ?.toList()
    ?.filterIsInstance<DefaultMutableTreeNode>()
    ?.forEach { it.userObject = createUserObject(it, END_HEIGHT) }
  tree.addTreeWillExpandListener(AnimatedTreeWillExpandListener())
  return JPanel(GridLayout(1, 2)).also {
    it.add(createTitledPanel("Default", JScrollPane(JTree())))
    it.add(createTitledPanel("Expand/Collapse Animations", JScrollPane(tree)))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createUserObject(node: DefaultMutableTreeNode, height: Int): Any {
  val title = node.userObject.toString()
  return SizeNode(title, height)
}

private fun createTitledPanel(title: String, c: Component): Component {
  val p = JPanel(BorderLayout())
  p.border = BorderFactory.createTitledBorder(title)
  p.add(c)
  return p
}

private class AnimatedTreeWillExpandListener : TreeWillExpandListener {
  // Running animations, keyed by the path of the parent node
  private val timers = ConcurrentHashMap<TreePath, Timer>()

  override fun treeWillExpand(e: TreeExpansionEvent) {
    val path = e.path
    stopAnimation(path)
    val children = getChildNodes(path)
    // The children are not visible yet, so there is no need to notify the TreeModel
    children.forEach { it.userObject = createUserObject(it, START_HEIGHT) }
    (e.source as? JTree)?.also { startExpandAnimation(it, path, children) }
  }

  @Throws(ExpandVetoException::class)
  override fun treeWillCollapse(e: TreeExpansionEvent) {
    val path = e.path
    // If an animation is still running, cancel it and collapse the node immediately
    val animating = stopAnimation(path)
    val children = getChildNodes(path)
    val tree = e.source
    if (!animating && tree is JTree && children.any { isFullHeight(it) }) {
      startCollapseAnimation(tree, path, children)
      throw ExpandVetoException(e)
    }
  }

  private fun startExpandAnimation(
    tree: JTree,
    path: TreePath,
    children: List<DefaultMutableTreeNode>,
  ) {
    val height = AtomicInteger(START_HEIGHT)
    startAnimation(path) {
      val h = height.incrementAndGet()
      updateNodeHeight(tree.model, children, h)
      if (h >= END_HEIGHT) {
        stopAnimation(path)
      }
    }
  }

  private fun startCollapseAnimation(
    tree: JTree,
    path: TreePath,
    children: List<DefaultMutableTreeNode>,
  ) {
    val height = AtomicInteger(END_HEIGHT)
    startAnimation(path) {
      val h = height.decrementAndGet()
      updateNodeHeight(tree.model, children, h)
      if (h <= START_HEIGHT) {
        stopAnimation(path)
        // The children are no longer full height, so this collapse is not vetoed
        tree.collapsePath(path)
      }
    }
  }

  private fun startAnimation(path: TreePath, listener: ActionListener) {
    val timer = Timer(DELAY, listener)
    timers[path] = timer
    timer.start()
  }

  private fun stopAnimation(path: TreePath): Boolean {
    val timer = timers.remove(path)
    timer?.stop()
    return timer != null
  }

  private fun getChildNodes(path: TreePath): List<DefaultMutableTreeNode> {
    val parent = path.lastPathComponent as? TreeNode ?: return emptyList()
    return parent.children().toList().filterIsInstance<DefaultMutableTreeNode>()
  }

  private fun isFullHeight(node: DefaultMutableTreeNode) =
    (node.userObject as? SizeNode)?.height == END_HEIGHT

  private fun updateNodeHeight(
    model: TreeModel,
    nodes: List<DefaultMutableTreeNode>,
    height: Int,
  ) {
    nodes.forEach {
      val uo = createUserObject(it, height)
      model.valueForPathChanged(TreePath(it.path), uo)
    }
  }
}

private class HeightTreeCellRenderer : DefaultTreeCellRenderer() {
  override fun getTreeCellRendererComponent(
    tree: JTree,
    value: Any,
    selected: Boolean,
    expanded: Boolean,
    leaf: Boolean,
    row: Int,
    hasFocus: Boolean,
  ): Component {
    val c = super.getTreeCellRendererComponent(
      tree,
      value,
      selected,
      expanded,
      leaf,
      row,
      hasFocus,
    )
    val uo = (value as? DefaultMutableTreeNode)?.userObject
    if (c is JLabel && uo is SizeNode) {
      // The renderer is shared by all nodes, so clear the size set for the previous node
      c.preferredSize = null
      c.text = uo.label
      c.preferredSize = c.preferredSize.also { it.height = uo.height }
    }
    return c
  }
}

private data class SizeNode(
  val label: String,
  val height: Int,
) {
  override fun toString() = label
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
