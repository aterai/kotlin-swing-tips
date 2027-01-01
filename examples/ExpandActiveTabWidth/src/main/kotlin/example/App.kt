package example

import java.awt.*
import javax.imageio.ImageIO
import javax.swing.*

fun createUI(): Component {
  val tabbedPane = CompactTabbedPane()
  // [XP Style Icons - Download](https://xp-style-icons.en.softonic.com/)
  listOf(
    "example/wi0009-16.png",
    "example/wi0054-16.png",
    "example/wi0062-16.png",
    "example/wi0063-16.png",
    "example/wi0124-16.png",
    "example/wi0126-16.png",
  ).forEach { path ->
    tabbedPane.addTab(path, makeIcon(path), JLabel(path), path)
  }
  return JPanel(BorderLayout()).also {
    it.add(tabbedPane)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeIcon(path: String): Icon {
  val url = Thread.currentThread().contextClassLoader.getResource(path)
  return url?.openStream()?.use(ImageIO::read)?.let(::ImageIcon)
    ?: UIManager.getIcon("html.missingImage")
}

private class CompactTabbedPane : JTabbedPane(TOP, SCROLL_TAB_LAYOUT) {
  override fun doLayout() {
    // Update the preferred sizes of the tab components before the tab bounds are calculated
    updateTabSelectionState()
    super.doLayout()
  }

  override fun insertTab(
    title: String?,
    icon: Icon?,
    c: Component?,
    tip: String?,
    index: Int,
  ) {
    super.insertTab(title, icon, c, tip, index)
    // The index may shift if the component has already been added
    setTabComponentAt(indexOfComponent(c), ShrinkLabel(title, icon))
  }

  private fun updateTabSelectionState() {
    if (tabPlacement == TOP || tabPlacement == BOTTOM) {
      for (i in 0..<tabCount) {
        (getTabComponentAt(i) as? ShrinkLabel)?.isSelected = i == selectedIndex
      }
    }
  }
}

private class ShrinkLabel(
  title: String?,
  icon: Icon?,
) : JLabel(title, icon, LEFT) {
  var isSelected = false

  override fun getPreferredSize() = super.getPreferredSize()?.also {
    if (!isSelected) {
      it.width = icon?.iconWidth ?: it.width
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
