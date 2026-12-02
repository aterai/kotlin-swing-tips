package example

import java.awt.*
import javax.swing.*

fun createUI(): Component {
  val p1 = JPanel(FlowLayout(FlowLayout.LEFT, 10, 10))
  val p2 = ScrollableWrapPanel(ScrollableWrapLayout(FlowLayout.LEFT, 10, 10))
  return JPanel(GridLayout(2, 1)).also {
    it.add(createPanel(p1))
    it.add(createPanel(p2))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createPanel(box: JPanel): Component {
  listOf(
    ListItem("red", ColorIcon(Color.RED)),
    ListItem("green", ColorIcon(Color.GREEN)),
    ListItem("blue", ColorIcon(Color.BLUE)),
    ListItem("cyan", ColorIcon(Color.CYAN)),
    ListItem("darkGray", ColorIcon(Color.DARK_GRAY)),
    ListItem("gray", ColorIcon(Color.GRAY)),
    ListItem("lightGray", ColorIcon(Color.LIGHT_GRAY)),
    ListItem("magenta", ColorIcon(Color.MAGENTA)),
    ListItem("orange", ColorIcon(Color.ORANGE)),
    ListItem("pink", ColorIcon(Color.PINK)),
    ListItem("yellow", ColorIcon(Color.YELLOW)),
    ListItem("black", ColorIcon(Color.BLACK)),
    ListItem("white", ColorIcon(Color.WHITE)),
  ).forEach {
    val button = JButton(it.icon)
    val label = JLabel(it.title, SwingConstants.CENTER)
    val p = JPanel(BorderLayout())
    p.add(button)
    p.add(label, BorderLayout.SOUTH)
    box.add(p)
  }
  return JScrollPane(box)
}

private class ScrollableWrapPanel(
  layout: LayoutManager,
) : JPanel(layout),
  Scrollable {
  override fun getPreferredScrollableViewportSize(): Dimension? {
    val o = SwingUtilities.getUnwrappedParent(this)
    return (o as? JViewport)?.size ?: super.getPreferredSize()
  }

  override fun getScrollableUnitIncrement(
    visible: Rectangle,
    orientation: Int,
    dir: Int,
  ) = 32

  override fun getScrollableBlockIncrement(
    visible: Rectangle,
    orientation: Int,
    dir: Int,
  ) = 32

  override fun getScrollableTracksViewportWidth() = true

  override fun getScrollableTracksViewportHeight() = false
}

private class ScrollableWrapLayout(
  align: Int,
  hgap: Int,
  vgap: Int,
) : FlowLayout(align, hgap, vgap) {
  private val minHorizontalGap = hgap

  // Assuming all child components have the same preferred size, divide the
  // remaining space of the first row evenly among the n + 1 gaps
  // (including the left and right margins) of the n components in the row.
  private fun getPreferredHorizontalGap(
    target: Container,
    width: Int,
  ): Int {
    val insets = target.insets
    val availableWidth = width - insets.left - insets.right
    var usedWidth = minHorizontalGap
    var columns = 0
    // If all components fit in a single row, keep the minimum gap
    var gap = minHorizontalGap
    for (c in target.components) {
      if (c.isVisible) {
        val w = c.preferredSize.width
        if (columns > 0 && usedWidth + w + minHorizontalGap > availableWidth) {
          // The components wrap, so expand the gaps of the first row
          val componentsWidth = usedWidth - minHorizontalGap * (columns + 1)
          gap =
            minHorizontalGap.coerceAtLeast(
              (availableWidth - componentsWidth) / (columns + 1),
            )
          break
        }
        usedWidth += w + minHorizontalGap
        columns++
      }
    }
    return gap
  }

  override fun layoutContainer(target: Container) {
    hgap = getPreferredHorizontalGap(target, target.width)
    super.layoutContainer(target)
  }

  override fun preferredLayoutSize(target: Container): Dimension {
    synchronized(target.treeLock) {
      val parent = target.parent
      return if (parent is JViewport) {
        getWrappedLayoutSize(target, parent.width)
      } else {
        super.preferredLayoutSize(target)
      }
    }
  }

  // Calculate the wrapped height for the viewport width in the same way as
  // FlowLayout#layoutContainer(...), instead of using the positions of the
  // previous layout, which are stale after resizing.
  private fun getWrappedLayoutSize(
    target: Container,
    width: Int,
  ): Dimension {
    val gap = getPreferredHorizontalGap(target, width)
    val insets = target.insets
    val maxWidth = width - insets.left - insets.right - gap * 2
    var height = insets.top + insets.bottom + vgap
    var x = 0
    var rowHeight = 0
    for (c in target.components) {
      if (c.isVisible) {
        val d = c.preferredSize
        if (x > 0 && x + d.width > maxWidth) {
          height += rowHeight + vgap
          x = 0
          rowHeight = 0
        }
        x += (if (x > 0) gap else 0) + d.width
        rowHeight = rowHeight.coerceAtLeast(d.height)
      }
    }
    if (rowHeight > 0) {
      height += rowHeight + vgap
    }
    return Dimension(width, height)
  }
}

private data class ListItem(
  val title: String,
  val icon: Icon,
)

private class ColorIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
    g2.paint = color
    g2.fillRect(0, 0, iconWidth, iconHeight)
    g2.dispose()
  }

  override fun getIconWidth() = 32

  override fun getIconHeight() = 32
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
