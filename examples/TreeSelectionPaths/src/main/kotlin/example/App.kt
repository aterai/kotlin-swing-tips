package example

import java.awt.*
import javax.swing.*
import javax.swing.event.TreeExpansionEvent
import javax.swing.event.TreeWillExpandListener
import javax.swing.tree.TreeNode

fun createUI(): Component {
  val tree = JTree()
  // Prevent the node being expanded from being expanded again
  // when its children are selected in treeWillExpand(...)
  tree.expandsSelectedPaths = false
  tree.addTreeWillExpandListener(object : TreeWillExpandListener {
    override fun treeWillExpand(e: TreeExpansionEvent) {
      val source = e.source as? JTree ?: return
      val path = e.path
      val node = path.lastPathComponent
      if (node is TreeNode && source.isPathSelected(path)) {
        val anchor = source.anchorSelectionPath
        val lead = source.leadSelectionPath
        val paths = node
          .children()
          .toList()
          .map { path.pathByAddingChild(it) }
          .toTypedArray()
        source.addSelectionPaths(paths)
        // addSelectionPaths(...) moves the anchor and lead to the last child
        source.anchorSelectionPath = anchor
        source.leadSelectionPath = lead
      }
    }

    override fun treeWillCollapse(e: TreeExpansionEvent) {
      // do nothing
    }
  })
  return JPanel(GridLayout(1, 2, 5, 5)).also {
    it.add(JScrollPane(JTree()))
    it.add(JScrollPane(tree))
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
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
