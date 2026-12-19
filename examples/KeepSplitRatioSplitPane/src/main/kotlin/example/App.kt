package example

import java.awt.*
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.math.BigDecimal
import java.math.RoundingMode
import javax.swing.*

fun createUI(): Component {
  val split1 = createSplitPane("Default(ResizeWeight:0.5)")
  val split2 = createSplitPane("SplitPaneWrapper(Keep ratio)")
  val splitPanes = listOf(split1, split2)
  val menu = JMenu("JSplitPane")
  menu.add("resetToPreferredSizes").addActionListener {
    splitPanes.forEach { it.resetToPreferredSizes() }
  }
  val menuBar = JMenuBar()
  menuBar.add(menu)
  EventQueue.invokeLater {
    split1.rootPane.jMenuBar = menuBar
    splitPanes.forEach { s -> s.setDividerLocation(.5) }
  }
  return JPanel(GridLayout(0, 1, 0, 0)).also {
    it.add(split1)
    it.add(SplitPaneWrapper(split2))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createSplitPane(title: String): JSplitPane {
  val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT)
  split.border = BorderFactory.createTitledBorder(title)
  split.leftComponent = createLabel(Color.CYAN)
  split.rightComponent = createLabel(Color.ORANGE)
  split.resizeWeight = .5
  return split
}

private fun createLabel(color: Color): JLabel {
  val label = JLabel(" ", SwingConstants.CENTER)
  label.isOpaque = true
  label.background = color
  label.addComponentListener(object : ComponentAdapter() {
    override fun componentResized(e: ComponentEvent) {
      label.text = "%04dpx".format(label.width)
    }
  })
  return label
}

private class SplitPaneWrapper(
  private val split: JSplitPane,
) : JPanel(BorderLayout()) {
  init {
    add(split)
  }

  override fun doLayout() {
    val oldSize = getOrientedSize(split)
    if (!split.isShowing || oldSize <= 0) {
      // The split ratio cannot be computed yet (avoid division by zero)
      super.doLayout()
      return
    }
    val location = split.dividerLocation
    // Round the ratio to two decimal places so that rounding errors
    // do not accumulate over repeated resizing
    val ratio = BigDecimal
      .valueOf(location / oldSize.toDouble())
      .setScale(2, RoundingMode.HALF_UP)
      .toDouble()
    super.doLayout()
    EventQueue.invokeLater {
      val newSize = getOrientedSize(split)
      // Do not move the divider if the JSplitPane has not been resized
      if (newSize != oldSize) {
        split.dividerLocation = Math.round(newSize * ratio).toInt()
      }
    }
  }

  private fun getOrientedSize(sp: JSplitPane): Int {
    val b = sp.orientation == JSplitPane.VERTICAL_SPLIT
    return if (b) {
      sp.height - sp.dividerSize
    } else {
      sp.width - sp.dividerSize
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
