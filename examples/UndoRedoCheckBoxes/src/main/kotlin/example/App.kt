package example

import java.awt.*
import java.awt.event.ActionEvent
import java.math.BigInteger
import javax.swing.*
import javax.swing.undo.AbstractUndoableEdit
import javax.swing.undo.UndoManager
import javax.swing.undo.UndoableEditSupport

private const val BIT_LENGTH = 50
private val ZERO_PAD = "0".repeat(BIT_LENGTH)
private var status = BigInteger("111000111", 2)
private val undoSupport = UndoableEditSupport()
private val label = JLabel(print(status))
private val panel = JPanel()
private val um = UndoManager()
private val undoAction = UndoAction(um)
private val redoAction = RedoAction(um)
private val selectAllAction = object : AbstractAction("select all") {
  override fun actionPerformed(e: ActionEvent) {
    // 2^BIT_LENGTH - 1: the lowest BIT_LENGTH bits are all set
    changeStatus(BigInteger.ONE.shiftLeft(BIT_LENGTH).subtract(BigInteger.ONE))
  }
}
private val clearAllAction = object : AbstractAction("clear all") {
  override fun actionPerformed(e: ActionEvent) {
    changeStatus(BigInteger.ZERO)
  }
}

fun createUI(): Component {
  undoSupport.addUndoableEditListener(um)
  val box = Box.createHorizontalBox()
  box.add(Box.createHorizontalGlue())
  for (a in listOf(undoAction, redoAction, selectAllAction, clearAllAction)) {
    box.add(JButton(a))
    box.add(Box.createHorizontalStrut(2))
  }
  for (i in 0..<BIT_LENGTH) {
    panel.add(makeCheckBox(i))
  }
  return JPanel(BorderLayout()).also {
    it.add(label, BorderLayout.NORTH)
    it.add(panel)
    it.add(box, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeCheckBox(idx: Int): JCheckBox {
  val c = JCheckBox((idx + 1).toString(), status.testBit(idx))
  c.addActionListener { e ->
    (e.source as? JCheckBox)?.also {
      changeStatus(if (it.isSelected) status.setBit(idx) else status.clearBit(idx))
    }
  }
  return c
}

private fun changeStatus(newValue: BigInteger) {
  // Skip edits that change nothing, otherwise undo would appear to do nothing
  if (newValue != status) {
    undoSupport.postEdit(StatusEdit(status, newValue))
    updateCheckBoxes(newValue)
  }
}

private fun updateCheckBoxes(value: BigInteger) {
  status = value
  for (i in 0..<BIT_LENGTH) {
    (panel.getComponent(i) as? JCheckBox)?.isSelected = status.testBit(i)
  }
  label.text = print(status)
}

private class StatusEdit(
  private val oldValue: BigInteger,
  private val newValue: BigInteger,
) : AbstractUndoableEdit() {
  override fun undo() {
    super.undo()
    updateCheckBoxes(oldValue)
  }

  override fun redo() {
    super.redo()
    updateCheckBoxes(newValue)
  }
}

private fun print(l: BigInteger): String {
  val b = l.toString(2)
  val count = l.bitCount()
  return "<html>0b" + ZERO_PAD.substring(b.length) + b + "<br/> count: " + count
}

private class UndoAction(
  private val um: UndoManager,
) : AbstractAction("undo") {
  override fun actionPerformed(e: ActionEvent) {
    if (um.canUndo()) {
      um.undo()
    }
  }
}

private class RedoAction(
  private val um: UndoManager,
) : AbstractAction("redo") {
  override fun actionPerformed(e: ActionEvent) {
    if (um.canRedo()) {
      um.redo()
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
