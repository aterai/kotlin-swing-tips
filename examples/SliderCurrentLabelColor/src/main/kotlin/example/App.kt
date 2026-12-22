package example

import java.awt.*
import javax.swing.*
import javax.swing.event.ChangeEvent
import javax.swing.event.ChangeListener

fun createUI(): Component {
  val slider1 = createSlider()
  slider1.model.addChangeListener(SliderLabelChangeListener(slider1))

  val texts = listOf("A", "B", "C", "D", "E")
  val slider2 = JSlider(0, texts.size - 1, 0)
  val listener = SliderLabelChangeListener(slider2)
  slider2.model.addChangeListener(listener)
  slider2.snapToTicks = true
  slider2.paintTicks = true
  slider2.paintLabels = true
  slider2.majorTickSpacing = 1
  val labelTable = slider2.labelTable
  if (labelTable is Map<*, *>) {
    labelTable.forEach { key, value ->
      if (key is Int && value is JLabel) {
        value.text = texts[key]
      }
    }
  }
  slider2.labelTable = labelTable // updateLabelUIs()
  // Highlight the label of the initial value
  listener.stateChanged(ChangeEvent(slider2.model))

  val box = Box.createVerticalBox()
  box.add(Box.createVerticalStrut(5))
  box.add(createTitledPanel("Default", createSlider()))
  box.add(Box.createVerticalStrut(5))
  box.add(createTitledPanel("setMajorTickSpacing(10)", slider1))
  box.add(Box.createVerticalStrut(5))
  box.add(createTitledPanel("setMajorTickSpacing(0)", slider2))
  box.add(Box.createVerticalGlue())

  slider1.value = 40

  val p = JPanel(BorderLayout(5, 5))
  p.add(box)
  p.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  p.preferredSize = Dimension(320, 240)
  return p
}

private fun createSlider(): JSlider {
  val slider = JSlider(0, 100)
  slider.majorTickSpacing = 10
  slider.paintLabels = true
  slider.snapToTicks = true
  slider.paintTicks = true
  return slider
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

private class SliderLabelChangeListener(
  private val slider: JSlider,
) : ChangeListener {
  private var prevLabel: Component? = null
  private var prevColor: Color? = null

  override fun stateChanged(e: ChangeEvent) {
    val value = (e.source as? BoundedRangeModel)?.value ?: return
    // Only switch the highlight when the knob reaches a value that has a label,
    // so the last passed label stays highlighted between labels.
    // This also works with any minimum value and any custom label table.
    val label = (slider.labelTable as? Map<*, *>)?.get(value) as? Component
    if (label != null && label != prevLabel) {
      // Restore the original label color: JSlider#getForeground() cannot be used
      // because it can be the same as the background color (e.g. WindowsLookAndFeel)
      prevLabel?.foreground = prevColor
      prevColor = label.foreground
      label.foreground = Color.RED
      slider.repaint()
      prevLabel = label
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
