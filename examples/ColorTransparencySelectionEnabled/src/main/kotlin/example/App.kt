package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import javax.swing.*
import javax.swing.colorchooser.AbstractColorChooserPanel
import javax.swing.plaf.basic.BasicColorChooserUI

// Index of the alpha JSlider and JSpinner in the RGB ColorChooserPanel
// (the CMYK ColorChooserPanel has them at index 4)
private const val ALPHA_INDEX = 3
private val defaultRadio = JRadioButton("Default")
private val enabledRadio = JRadioButton("setEnabled(false)", true)

fun createUI(): Component {
  val label = object : JLabel() {
    override fun paintComponent(g: Graphics) {
      // Keep the label non-opaque and fill the background here,
      // so that the parent is repainted behind a translucent color
      g.color = background
      g.fillRect(0, 0, width, height)
      super.paintComponent(g)
    }
  }
  label.background = Color.WHITE

  val button = JButton("open JColorChooser")
  button.addActionListener {
    val color = getColor(button.rootPane)
    if (color != null) {
      label.background = color
    }
  }

  return JPanel(BorderLayout(10, 10)).also {
    it.add(createBox(), BorderLayout.NORTH)
    it.add(label)
    it.add(button, BorderLayout.SOUTH)
    it.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun getColor(parent: Container): Color? {
  val rgbName = UIManager.getString("ColorChooser.rgbNameText", parent.locale)
  val cc = object : JColorChooser() {
    override fun updateUI() {
      super.updateUI()
      if ("GTK".equals(UIManager.getLookAndFeel().id)) {
        setUI(BasicColorChooserUI())
      }
    }
  }
  val rgbPanels = cc.chooserPanels.filter { it.displayName == rgbName }
  // Replacing the chooser panels rebuilds their child components,
  // so the alpha components must be changed after this call
  cc.chooserPanels = rgbPanels.toTypedArray()
  if (!defaultRadio.isSelected) {
    // Java 9: it.setColorTransparencySelectionEnabled(false)
    rgbPanels.forEach { disableTransparencySelection(it) }
  }
  val ok = ColorTracker(cc)
  val dialog = JColorChooser.createDialog(parent, "title", true, cc, ok, null)
  dialog.isVisible = true // blocks until user brings dialog down...
  dialog.dispose()
  return ok.color
}

private fun disableTransparencySelection(p: AbstractColorChooserPanel) {
  val alphaName = UIManager.getString("ColorChooser.rgbAlphaText", p.locale)
  val list = SwingUtils.descendants(p)
  list
    .filterIsInstance<JLabel>()
    .filter { it.text == alphaName }
    .forEach { disableOrHide(it) }
  list.filterIsInstance<JSlider>().getOrNull(ALPHA_INDEX)?.also { disableOrHide(it) }
  list.filterIsInstance<JSpinner>().getOrNull(ALPHA_INDEX)?.also { disableOrHide(it) }
}

private fun disableOrHide(c: Component) {
  if (enabledRadio.isSelected) {
    c.isEnabled = false
  } else {
    c.isVisible = false
  }
}

private fun createBox(): Box {
  val box = Box.createVerticalBox()
  box.border = BorderFactory.createTitledBorder("ColorTransparencySelectionEnabled")
  val bg = ButtonGroup()
  val visibleRadio = JRadioButton("setVisible(false)")
  for (r in listOf(defaultRadio, enabledRadio, visibleRadio)) {
    bg.add(r)
    box.add(r)
  }
  return box
}

private class ColorTracker(
  private val chooser: JColorChooser,
) : ActionListener {
  var color: Color? = null
    private set

  override fun actionPerformed(e: ActionEvent) {
    color = chooser.color
  }
}

object SwingUtils {
  fun descendants(parent: Container): List<Component> = parent.components
    .filterIsInstance<Container>()
    .flatMap { listOf(it) + descendants(it) }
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
