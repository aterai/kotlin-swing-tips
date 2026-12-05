package example

import java.awt.*
import javax.swing.*
import javax.swing.tree.TreeNode
import javax.swing.tree.TreePath

// Expanding or Collapsing All Nodes in a JTree Component (Java Developers Almanac Example)
// http://www.exampledepot.com/egs/javax.swing.tree/ExpandAll.html
fun visitAll(
  tree: JTree,
  parent: TreePath,
  expand: Boolean,
) {
  val node = parent.lastPathComponent as? TreeNode ?: return
  // A leaf node can be neither expanded nor collapsed, so stop the recursion here
  if (node.isLeaf) {
    return
  }
  for (i in 0..<node.childCount) {
    visitAll(tree, parent.pathByAddingChild(node.getChildAt(i)), expand)
  }
  if (expand) {
    tree.expandPath(parent)
  } else {
    tree.collapsePath(parent)
  }
}

// Expand or collapse a JTree - Real's Java How-to
// https://www.rgagnon.com/javadetails/java-0210.html
fun expandAll(tree: JTree) {
  // rowCount increases as rows are expanded, so it must be re-evaluated on every iteration
  var row = 0
  while (row < tree.rowCount) {
    tree.expandRow(row)
    row++
  }
}

fun collapseAll(tree: JTree) {
  // Collapse from the bottom so that the indices of the remaining rows are not shifted
  for (row in tree.rowCount - 1 downTo 0) {
    tree.collapseRow(row)
  }
}

private fun getRootPath(tree: JTree) = TreePath(tree.model.root)

fun createUI(): Component {
  val tree = JTree()

  val expandButtonA = JButton("expand A")
  expandButtonA.addActionListener { expandAll(tree) }

  val collapseButtonA = JButton("collapse A")
  collapseButtonA.addActionListener { collapseAll(tree) }

  val expandButtonB = JButton("expand B")
  expandButtonB.addActionListener { visitAll(tree, getRootPath(tree), true) }

  val collapseButtonB = JButton("collapse B")
  collapseButtonB.addActionListener { visitAll(tree, getRootPath(tree), false) }

  val buttons = JPanel(GridLayout(0, 1, 2, 2))
  listOf(expandButtonA, collapseButtonA, expandButtonB, collapseButtonB)
    .forEach { buttons.add(it) }

  val panel = JPanel(BorderLayout())
  panel.add(buttons, BorderLayout.NORTH)

  return JPanel(BorderLayout()).also {
    it.add(panel, BorderLayout.EAST)
    it.add(JScrollPane(tree))
    it.preferredSize = Dimension(320, 240)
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
