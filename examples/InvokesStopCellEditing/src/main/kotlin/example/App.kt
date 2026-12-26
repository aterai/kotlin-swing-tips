package example

import java.awt.*
import javax.swing.*
import javax.swing.event.TreeSelectionListener

fun createUI(): Component {
  val tree = JTree()
  tree.isEditable = true
  // DefaultTreeCellEditor registers itself as a TreeSelectionListener of the JTree,
  // so remove the previous one whenever the cell editor is replaced
  tree.addPropertyChangeListener(JTree.CELL_EDITOR_PROPERTY) { e ->
    (e.oldValue as? TreeSelectionListener)?.also {
      tree.removeTreeSelectionListener(it)
    }
  }

  val check = JCheckBox("InvokesStopCellEditing")
  check.addActionListener { e ->
    tree.invokesStopCellEditing = (e.source as? JCheckBox)?.isSelected == true
  }

  return JPanel(BorderLayout(5, 5)).also {
    it.add(check, BorderLayout.NORTH)
    it.add(JScrollPane(tree))
    it.add(JTextField(), BorderLayout.SOUTH)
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
