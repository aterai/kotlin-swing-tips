package example

import java.awt.*
import javax.swing.*
import javax.swing.border.Border
import javax.swing.border.TitledBorder

fun createUI(): Component {
  val cl = Thread.currentThread().contextClassLoader
  val url = cl.getResource("example/16x16.png")
  val path = url?.toString() ?: "html.missingImage"
  val icon = url?.let { ImageIcon(it) } ?: UIManager.getIcon(path)
  val title1 = "<html><img src='$path' />test"
  val img = "<img src='$path' />"
  val tr = "<tr><td>$img</td><td>test</td></tr>"
  val title2 = "<html><table cellpadding='0'>$tr</table>"

  // Leading spaces in the title make room for the icon painted at a fixed position
  val border3 = object : TitledBorder("  test") {
    override fun paintBorder(
      c: Component,
      g: Graphics,
      x: Int,
      y: Int,
      width: Int,
      height: Int,
    ) {
      super.paintBorder(c, g, x, y, width, height)
      icon.paintIcon(c, g, x + 5, y)
    }
  }

  val label = JLabel("test", icon, SwingConstants.LEADING)
  val titledBorderBorder = UIManager.getBorder("TitledBorder.border")
  val border4 = ComponentTitledBorder(label, titledBorderBorder)

  return JPanel(GridLayout(4, 1, 5, 5)).also {
    it.add(createComponent(title1, BorderFactory.createTitledBorder(title1)))
    it.add(createComponent(title2, BorderFactory.createTitledBorder(title2)))
    it.add(createComponent("TitledBorder#paintBorder(...)", border3))
    it.add(createComponent("ComponentTitledBorder", border4))
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createComponent(
  text: String,
  border: Border,
): Component {
  val label = JLabel()
  // Show the HTML title string as plain text
  label.putClientProperty("html.disable", true)
  label.text = text
  // Set the border on a wrapper panel: since JDK-8349111 (JDK 11.0.28, 17.0.16, 21.0.8,
  // 24.0.2, 25 and later), TitledBorder copies the "html.disable" client property
  // of the bordered component to its title label
  return JPanel(BorderLayout()).also {
    it.border = border
    it.add(label)
  }
}

private class ComponentTitledBorder(
  private val comp: Component,
  private val border: Border,
) : Border {
  init {
    (comp as? JComponent)?.isOpaque = true
  }

  override fun isBorderOpaque() = true

  override fun paintBorder(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
  ) {
    if (c is Container) {
      val borderInsets = border.getBorderInsets(c)
      val insets = getBorderInsets(c)
      // Center the inner border line vertically on the title component
      val offsetY = (insets.top - borderInsets.top) / 2
      border.paintBorder(c, g, x, y + offsetY, width, height - offsetY)
      val size = comp.preferredSize
      val rect = Rectangle(x + OFFSET, y, size.width, size.height)
      // SwingUtilities#paintComponent(...) also sets the bounds of the component
      SwingUtilities.paintComponent(g, comp, c, rect)
    }
  }

  override fun getBorderInsets(c: Component): Insets {
    val size = comp.preferredSize
    val i = border.getBorderInsets(c)
    // Return a new Insets instead of modifying the one returned by the inner border
    return Insets(i.top.coerceAtLeast(size.height), i.left, i.bottom, i.right)
  }

  companion object {
    private const val OFFSET = 5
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
