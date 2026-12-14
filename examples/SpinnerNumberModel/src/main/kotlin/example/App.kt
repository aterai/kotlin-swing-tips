package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  // Kotlin does not widen numeric types implicitly, so Byte, Short and Long arguments
  // select the (Number, Comparable, Comparable, Number) constructor and keep their types
  val typedModels = listOf(
    SpinnerNumberModel(Byte.MAX_VALUE, 0.toByte(), Byte.MAX_VALUE, 1.toByte()),
    SpinnerNumberModel(Short.MAX_VALUE, 0.toShort(), Short.MAX_VALUE, 1.toShort()),
    SpinnerNumberModel(Int.MAX_VALUE, 0, Int.MAX_VALUE, 1),
    createLongModel(Long.MAX_VALUE),
  )
  val longModels = listOf(
    createLongModel(Byte.MAX_VALUE.toLong()),
    createLongModel(Short.MAX_VALUE.toLong()),
    createLongModel(Int.MAX_VALUE.toLong()),
    createLongModel(Long.MAX_VALUE),
  )

  val box = Box.createVerticalBox()
  val title1 = "Byte, Short, Integer, Long"
  box.add(createTitledPanel(title1, createSpinnerListPanel(typedModels)))
  val title2 = "Long.valueOf"
  box.add(createTitledPanel(title2, createSpinnerListPanel(longModels)))
  box.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)

  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createLongModel(max: Long) = SpinnerNumberModel(max, 0L, max, 1L)

private fun createSpinnerListPanel(list: List<SpinnerNumberModel>): Box {
  val box = Box.createVerticalBox()
  list.map { JSpinner(it) }.forEach {
    box.add(it)
    box.add(Box.createVerticalStrut(2))
  }
  return box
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
