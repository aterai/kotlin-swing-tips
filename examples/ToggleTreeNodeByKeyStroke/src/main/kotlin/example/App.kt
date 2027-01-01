package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.*

fun createUI(): Component {
  val tree = JTree()
  tree.setBorder(BorderFactory.createTitledBorder("Ctrl+T: toggle TreeNode"))
  val im = tree.getInputMap(JComponent.WHEN_FOCUSED)
  val ctrl = InputEvent.CTRL_DOWN_MASK
  // "toggle" is the action name registered by BasicTreeUI (TreeToggleAction)
  im.put(KeyStroke.getKeyStroke(KeyEvent.VK_T, ctrl), "toggle")
  val ctrlShift = ctrl or InputEvent.SHIFT_DOWN_MASK
  im.put(KeyStroke.getKeyStroke(KeyEvent.VK_T, ctrlShift), "toggleExpandedState")
  val act = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      toggleExpandedState(tree)
    }
  }
  tree.actionMap.put("toggleExpandedState", act)
  return JPanel(BorderLayout(2, 2)).also {
    it.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5))
    it.add(JScrollPane(tree))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun toggleExpandedState(tree: JTree) {
  // The path is null if there is no visible lead row, and JTree ignores null paths
  val path = tree.getPathForRow(tree.leadSelectionRow)
  if (tree.isExpanded(path)) {
    tree.collapsePath(path)
  } else {
    tree.expandPath(path) // does nothing if the node is a leaf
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
