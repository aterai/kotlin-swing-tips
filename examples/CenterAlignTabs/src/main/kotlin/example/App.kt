package example

import com.sun.java.swing.plaf.windows.WindowsTabbedPaneUI
import java.awt.*
import javax.swing.*
import javax.swing.plaf.metal.MetalTabbedPaneUI
import javax.swing.plaf.synth.SynthTabbedPaneUI
import kotlin.math.max

fun createUI(): Component {
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(GridLayout(2, 1)).also {
    it.add(makeTitledPanel("Nimbus.Overrides", CenteredTabbedPane()))
    it.add(makeTitledPanel("getTabAreaInsets(...)", CenteredUiTabbedPane()))
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeTitledPanel(
  title: String,
  tabbedPane: JTabbedPane,
): Component {
  tabbedPane.addTab("JTree", JScrollPane(JTree()))
  tabbedPane.addTab("JSplitPane", JSplitPane())
  tabbedPane.addTab("JTable", JScrollPane(JTable(5, 3)))
  tabbedPane.setComponentPopupMenu(TabbedPanePopupMenu())
  return JPanel(BorderLayout()).also {
    it.border = BorderFactory.createTitledBorder(title)
    it.add(tabbedPane)
  }
}

private class CenteredTabbedPane : JTabbedPane() {
  override fun updateUI() {
    // NimbusStyle merges inherited overrides into defaults shared by all components,
    // so clear them to keep the old margins from leaking into other JTabbedPanes
    putClientProperty("Nimbus.Overrides", null)
    super.updateUI()
  }

  override fun doLayout() {
    val placement = getTabPlacement()
    if (placement == TOP || placement == BOTTOM) {
      // Changing the margins revalidates this component,
      // so defer it until the current layout has finished
      EventQueue.invokeLater { updateTabAreaMargins() }
    }
    super.doLayout()
  }

  private fun updateTabAreaMargins() {
    val totalTabWidth = (0..<tabCount).sumOf { getBoundsAt(it).width }
    val r = SwingUtilities.calculateInnerArea(this, null)
    val leftMargin = max(0, (r.width - totalTabWidth) / 2)
    val overrides = UIDefaults()
    overrides.put(
      "TabbedPane:TabbedPaneTabArea.contentMargins",
      Insets(3, leftMargin, 4, 0),
    )
    // UIDefaults are compared by content, so setting the same margins again
    // fires no PropertyChangeEvent and does not cause an endless layout loop
    putClientProperty("Nimbus.Overrides", overrides)
    putClientProperty("Nimbus.Overrides.InheritDefaults", true)
  }
}

private class CenteredUiTabbedPane : JTabbedPane() {
  override fun updateUI() {
    super.updateUI()
    if (getUI() is SynthTabbedPaneUI) {
      setUI(CenteredSynthTabbedPaneUI())
    } else if (getUI() is MetalTabbedPaneUI) {
      setUI(CenteredMetalTabbedPaneUI())
    } else if (UIManager.getLookAndFeel().id.startsWith("Windows")) {
      // WindowsTabbedPaneUI does not exist on other platforms,
      // so refer to its subclass only when a Windows LookAndFeel is in use
      setUI(CenteredWindowsTabbedPaneUI())
    }
  }
}

private class CenteredSynthTabbedPaneUI : SynthTabbedPaneUI() {
  override fun getTabAreaInsets(tabPlacement: Int): Insets {
    val insets = super.getTabAreaInsets(tabPlacement)
    return centerTabs(tabPane, tabPlacement, insets) {
      calculateTabWidth(tabPlacement, it, fontMetrics)
    }
  }
}

private class CenteredMetalTabbedPaneUI : MetalTabbedPaneUI() {
  override fun getTabAreaInsets(tabPlacement: Int): Insets {
    val insets = super.getTabAreaInsets(tabPlacement)
    return centerTabs(tabPane, tabPlacement, insets) {
      calculateTabWidth(tabPlacement, it, fontMetrics)
    }
  }
}

private class CenteredWindowsTabbedPaneUI : WindowsTabbedPaneUI() {
  override fun getTabAreaInsets(tabPlacement: Int): Insets {
    val insets = super.getTabAreaInsets(tabPlacement)
    return centerTabs(tabPane, tabPlacement, insets) {
      calculateTabWidth(tabPlacement, it, fontMetrics)
    }
  }
}

private fun centerTabs(
  tabs: JTabbedPane,
  tabPlacement: Int,
  insets: Insets,
  tabWidth: (Int) -> Int,
): Insets {
  var areaInsets = insets
  if (tabPlacement == SwingConstants.TOP || tabPlacement == SwingConstants.BOTTOM) {
    // The tab bounds are not available yet because these insets are used to
    // calculate them, so add up the widths calculated by the TabbedPaneUI
    val totalTabWidth = (0..<tabs.tabCount).sumOf(tabWidth)
    val r = SwingUtilities.calculateInnerArea(tabs, null)
    val margin = (r.width - totalTabWidth) / 2
    // Keep the default insets if there is not enough space to center the tabs
    if (margin > max(insets.left, insets.right)) {
      areaInsets = Insets(insets.top, margin, insets.bottom, 0)
    }
  }
  return areaInsets
}

private class TabbedPanePopupMenu : JPopupMenu() {
  private var count = 0
  private val closePage: JMenuItem
  private val closeAll: JMenuItem
  private val closeAllButActive: JMenuItem

  init {
    add("New tab").addActionListener {
      (invoker as? JTabbedPane)?.also {
        it.addTab("Title: $count", JLabel("Tab: $count"))
        it.selectedIndex = it.tabCount - 1
        count++
      }
    }
    addSeparator()
    closePage = add("Close")
    closePage.addActionListener {
      (invoker as? JTabbedPane)?.also {
        it.remove(it.selectedIndex)
      }
    }
    addSeparator()
    closeAll = add("Close all")
    closeAll.addActionListener {
      (invoker as? JTabbedPane)?.removeAll()
    }
    closeAllButActive = add("Close all but active")
    closeAllButActive.addActionListener {
      (invoker as? JTabbedPane)?.also {
        val tabIdx = it.selectedIndex
        val title = it.getTitleAt(tabIdx)
        val component = it.getComponentAt(tabIdx)
        it.removeAll()
        it.addTab(title, component)
      }
    }
  }

  override fun show(
    c: Component?,
    x: Int,
    y: Int,
  ) {
    (c as? JTabbedPane)?.also {
      closePage.isEnabled = it.indexAtLocation(x, y) >= 0
      closeAll.isEnabled = it.tabCount > 0
      closeAllButActive.isEnabled = it.tabCount > 0
      super.show(c, x, y)
    }
  }
}

private object LookAndFeelUtils {
  private var lookAndFeel = UIManager.getLookAndFeel().javaClass.name

  fun createLookAndFeelMenu(): JMenu {
    val menu = JMenu("LookAndFeel")
    val buttonGroup = ButtonGroup()
    for (info in UIManager.getInstalledLookAndFeels()) {
      val b = JRadioButtonMenuItem(info.name, info.className == lookAndFeel)
      initLookAndFeelAction(info, b)
      menu.add(b)
      buttonGroup.add(b)
    }
    return menu
  }

  fun initLookAndFeelAction(
    info: UIManager.LookAndFeelInfo,
    b: AbstractButton,
  ) {
    val cmd = info.className
    b.text = info.name
    b.actionCommand = cmd
    b.hideActionText = true
    b.addActionListener { setLookAndFeel(cmd) }
  }

  @Throws(
    ClassNotFoundException::class,
    InstantiationException::class,
    IllegalAccessException::class,
    UnsupportedLookAndFeelException::class,
  )
  private fun setLookAndFeel(newLookAndFeel: String) {
    val oldLookAndFeel = lookAndFeel
    if (oldLookAndFeel != newLookAndFeel) {
      UIManager.setLookAndFeel(newLookAndFeel)
      lookAndFeel = newLookAndFeel
      updateLookAndFeel()
    }
  }

  private fun updateLookAndFeel() {
    for (window in Window.getWindows()) {
      SwingUtilities.updateComponentTreeUI(window)
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      // UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
      UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")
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
