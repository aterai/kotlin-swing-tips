package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseListener
import java.awt.event.MouseWheelEvent
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.plaf.basic.BasicScrollBarUI
import javax.swing.plaf.synth.Region
import javax.swing.plaf.synth.SynthConstants
import javax.swing.plaf.synth.SynthContext
import javax.swing.plaf.synth.SynthLookAndFeel

fun createUI() = JPanel(GridLayout(2, 1)).also {
  it.add(makeOverlayTabbedPane())
  it.add(makeCardLayoutTabbedPane())
  it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  it.preferredSize = Dimension(320, 240)
}

private fun makeCardLayoutTabbedPane(): Component {
  val tabs = CardLayoutTabbedPane()
  tabs.addTab("1:JTree", ColorIcon(Color.RED), JScrollPane(JTree()))
  tabs.addTab("2:JTable", ColorIcon(Color.GREEN), JScrollPane(JTable(10, 3)))
  tabs.addTab("3:JTextArea", ColorIcon(Color.BLUE), JScrollPane(JTextArea()))
  tabs.addTab("4:JButton", ColorIcon(Color.CYAN), JButton("JButton"))
  tabs.addTab("5:JCheckBox", ColorIcon(Color.ORANGE), JCheckBox("JCheckBox"))
  tabs.addTab("6:JRadioButton", ColorIcon(Color.PINK), JRadioButton("JRadioButton"))
  tabs.addTab("7:JSplitPane", ColorIcon(Color.YELLOW), JSplitPane())
  EventQueue.invokeLater { tabs.tabArea.horizontalScrollBar.isVisible = false }
  return tabs
}

private fun makeOverlayTabbedPane(): Component {
  val buttonSize = 20
  val tabs = ClippedTitleTabbedPane()
  tabs.addTab("1:JTree", ColorIcon(Color.RED), JScrollPane(JTree()))
  tabs.addTab("2:JTable", ColorIcon(Color.GREEN), JScrollPane(JTable(10, 3)))
  tabs.addTab("3:JTextArea", ColorIcon(Color.BLUE), JScrollPane(JTextArea()))
  tabs.addTab("4:JButton", ColorIcon(Color.CYAN), JButton("JButton"))
  tabs.addTab("5:JCheckBox", ColorIcon(Color.ORANGE), JCheckBox("JCheckBox"))

  val button = object : JButton("⊽") {
    private var handler: MouseListener? = null

    override fun updateUI() {
      removeMouseListener(handler)
      super.updateUI()
      isFocusable = false
      isContentAreaFilled = false
      isFocusPainted = false
      border = BorderFactory.createEmptyBorder(4, 6, 4, 6)
      handler = object : MouseAdapter() {
        override fun mouseEntered(e: MouseEvent) {
          isContentAreaFilled = true
        }

        override fun mouseExited(e: MouseEvent) {
          isContentAreaFilled = false
        }
      }
      addMouseListener(handler)
    }

    override fun getPreferredSize(): Dimension {
      val d = super.getPreferredSize()
      d.width = buttonSize
      return d
    }

    override fun getAlignmentY() = TOP_ALIGNMENT
  }
  button.addActionListener { showPopup(button, createTabListPopup(tabs)) }
  val box = Box.createHorizontalBox()
  box.alignmentX = Component.LEFT_ALIGNMENT
  box.add(Box.createHorizontalGlue())
  box.add(button)

  val p = JPanel()
  p.layout = OverlayLayout(p)
  p.add(box)
  p.add(tabs)
  return p
}

private fun createTabListPopup(tabs: JTabbedPane): JPopupMenu {
  val popup = JPopupMenu()
  val selected = tabs.selectedIndex
  for (i in 0..<tabs.tabCount) {
    popup.add(createRadioMenuItem(tabs, i, i == selected))
  }
  return popup
}

private fun createRadioMenuItem(
  tabs: JTabbedPane,
  index: Int,
  selected: Boolean,
): JMenuItem {
  val item = JRadioButtonMenuItem(tabs.getTitleAt(index), selected)
  item.addActionListener { tabs.selectedIndex = index }
  return item
}

// Show the popup menu right-aligned just below the button
private fun showPopup(
  button: JButton,
  popup: JPopupMenu,
) {
  val x = button.x + button.width - popup.preferredSize.width - 1
  val y = button.y + button.height
  popup.show(button.parent, x, y)
}

private class CardLayoutTabbedPane : JPanel(BorderLayout()) {
  private val cardLayout = CardLayout()
  private val tabPanel = JPanel(FlowLayout(FlowLayout.LEADING, 0, 0))
  private val contentsPanel = JPanel(cardLayout)
  private val hiddenTabsButton = object : JButton("⊽") {
    private var handler: MouseListener? = null

    override fun updateUI() {
      removeMouseListener(handler)
      super.updateUI()
      isFocusable = false
      isContentAreaFilled = false
      isFocusPainted = false
      border = BorderFactory.createEmptyBorder(4, 6, 4, 6)
      handler = object : MouseAdapter() {
        override fun mouseEntered(e: MouseEvent) {
          isContentAreaFilled = true
        }

        override fun mouseExited(e: MouseEvent) {
          isContentAreaFilled = false
        }
      }
      addMouseListener(handler)
    }

    override fun getAlignmentY() = TOP_ALIGNMENT
  }
  private val group = ButtonGroup()
  val tabArea = object : JScrollPane(tabPanel) {
    override fun isOptimizedDrawingEnabled() = false // JScrollBar is overlap

    override fun updateUI() {
      super.updateUI()
      verticalScrollBar.setUI(OverlappedScrollBarUI())
      verticalScrollBar.isOpaque = false
      horizontalScrollBar.setUI(OverlappedScrollBarUI())
      horizontalScrollBar.isOpaque = false
      layout = OverlapScrollPaneLayout()
      setComponentZOrder(verticalScrollBar, 0)
      setComponentZOrder(horizontalScrollBar, 1)
      setComponentZOrder(viewport, 2)
      verticalScrollBarPolicy = VERTICAL_SCROLLBAR_NEVER
      horizontalScrollBarPolicy = HORIZONTAL_SCROLLBAR_ALWAYS
      background = Color.DARK_GRAY
      viewportBorder = BorderFactory.createEmptyBorder()
      border = BorderFactory.createEmptyBorder()
    }

    override fun getPreferredSize(): Dimension {
      val d = super.getPreferredSize()
      d.height = TABAREA_SIZE
      return d
    }
  }

  init {
    border = BorderFactory.createEmptyBorder(1, 1, 1, 1)
    background = Color(16, 16, 16)
    tabPanel.inheritsPopupMenu = true
    hiddenTabsButton.addActionListener {
      showPopup(hiddenTabsButton, createHiddenTabsPopup())
    }
    val buttons = JPanel(GridBagLayout())
    buttons.add(hiddenTabsButton)
    val header = JPanel(BorderLayout())
    header.add(JLayer(tabArea, HorizontalScrollLayerUI()))
    header.add(buttons, BorderLayout.EAST)
    add(header, BorderLayout.NORTH)
    add(contentsPanel)
  }

  private fun createHiddenTabsPopup(): JPopupMenu {
    val popup = JPopupMenu()
    // The tab panel is the view of the viewport, so the tab bounds and
    // the view rectangle share the same coordinate system
    val viewRect = tabArea.viewport.viewRect
    for (c in tabPanel.components) {
      if (c is AbstractButton && !viewRect.contains(c.bounds)) {
        popup.add(createHiddenTabMenuItem(c))
      }
    }
    return popup
  }

  private fun createHiddenTabMenuItem(tab: AbstractButton): JMenuItem {
    val title = (tab.getComponent(0) as? JLabel)?.text ?: ""
    val item = JRadioButtonMenuItem(title)
    item.addActionListener { selectTab(tab, title) }
    return item
  }

  private fun selectTab(
    tab: AbstractButton,
    title: String,
  ) {
    tab.isSelected = true
    cardLayout.show(contentsPanel, title)
    tabPanel.scrollRectToVisible(tab.bounds)
  }

  override fun doLayout() {
    val m = tabArea.horizontalScrollBar.model
    hiddenTabsButton.isVisible = m.maximum - m.extent > 0
    super.doLayout()
  }

  private fun createTabComponent(
    title: String,
    icon: Icon,
    comp: Component,
  ): Component {
    val tab = TabButton()
    tab.inheritsPopupMenu = true
    group.add(tab)
    tab.addMouseListener(object : MouseAdapter() {
      override fun mousePressed(e: MouseEvent) {
        if (SwingUtilities.isLeftMouseButton(e)) {
          (e.component as? AbstractButton)?.isSelected = true
          cardLayout.show(contentsPanel, title)
        }
      }
    })
    EventQueue.invokeLater { tab.isSelected = true }
    val label = JLabel(title, icon, SwingConstants.LEADING)
    label.foreground = Color.WHITE
    label.isOpaque = false
    val close = object : JButton(CloseTabIcon(Color(0xB0_B0_B0))) {
      override fun getPreferredSize() = Dimension(12, 12)
    }
    close.addActionListener { removeTab(tab, comp) }
    close.border = BorderFactory.createEmptyBorder()
    close.isFocusable = false
    close.isOpaque = false
    close.isContentAreaFilled = false
    close.pressedIcon = CloseTabIcon(Color(0xFE_FE_FE))
    close.rolloverIcon = CloseTabIcon(Color(0xA0_A0_A0))
    tab.add(label)
    tab.add(close, BorderLayout.EAST)
    return tab
  }

  private fun removeTab(
    tab: AbstractButton,
    comp: Component,
  ) {
    val wasSelected = tab.isSelected
    group.remove(tab)
    tabPanel.remove(tab)
    contentsPanel.remove(comp)
    // If the selected tab was closed, select the first remaining tab
    // (the last remaining tab must also be selected, hence "> 0")
    if (wasSelected && tabPanel.componentCount > 0) {
      (tabPanel.getComponent(0) as? AbstractButton)?.isSelected = true
      cardLayout.first(contentsPanel)
    }
    tabPanel.revalidate()
    tabPanel.repaint()
  }

  fun addTab(title: String, icon: Icon, comp: Component) {
    val tab = createTabComponent(title, icon, comp)
    tabPanel.add(tab)
    contentsPanel.add(comp, title)
    cardLayout.show(contentsPanel, title)
    EventQueue.invokeLater { tabPanel.scrollRectToVisible(tab.bounds) }
  }

  companion object {
    const val TABAREA_SIZE = 28
  }
}

private class TabButton : JToggleButton() {
  private val emptyBorder = BorderFactory.createEmptyBorder(2, 4, 4, 4)
  private val selectedBorder = BorderFactory.createCompoundBorder(
    BorderFactory.createMatteBorder(0, 0, 3, 0, Color(0xFA_00_AA_FF.toInt(), true)),
    BorderFactory.createEmptyBorder(2, 4, 1, 4),
  )
  private val pressedColor = Color(32, 32, 32)
  private val selectedColor = Color(48, 32, 32)
  private val rolloverColor = Color(48, 48, 48)

  init {
    layout = BorderLayout()
  }

  override fun updateUI() {
    super.updateUI()
    border = emptyBorder
    isContentAreaFilled = false
    isFocusPainted = false
    isOpaque = true
  }

  override fun setLayout(mgr: LayoutManager?) {
    super.setLayout(mgr)
  }

  override fun getPreferredSize(): Dimension {
    val d = super.getPreferredSize()
    d.height = CardLayoutTabbedPane.TABAREA_SIZE
    return d
  }

  override fun fireStateChanged() {
    val model = getModel()
    if (model.isEnabled) {
      when {
        model.isPressed || model.isArmed -> {
          background = pressedColor
          border = selectedBorder
        }

        isSelected -> {
          background = selectedColor
          border = selectedBorder
        }

        isRolloverEnabled && model.isRollover -> {
          background = rolloverColor
          border = emptyBorder
        }

        else -> {
          background = Color.GRAY
          border = emptyBorder
        }
      }
    } else {
      background = Color.GRAY
      border = emptyBorder
    }
    super.fireStateChanged()
  }
}

private class CloseTabIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.translate(x, y)
    g2.paint = color
    g2.drawLine(3, 3, 9, 9)
    g2.drawLine(9, 3, 3, 9)
    g2.dispose()
  }

  override fun getIconWidth() = 12

  override fun getIconHeight() = 12
}

private class ColorIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.translate(x, y)
    g2.paint = color
    g2.fillOval(1, 1, iconWidth - 2, iconHeight - 2)
    g2.dispose()
  }

  override fun getIconWidth() = 16

  override fun getIconHeight() = 16
}

private class OverlapScrollPaneLayout : ScrollPaneLayout() {
  override fun layoutContainer(parent: Container) {
    if (parent is JScrollPane) {
      val availR = SwingUtilities.calculateInnerArea(parent, null)
      if (colHead != null && colHead.isVisible) {
        val colHeadHeight = availR.height.coerceAtMost(colHead.preferredSize.height)
        colHead.setBounds(availR.x, availR.y, availR.width, colHeadHeight)
        availR.y += colHeadHeight
        availR.height -= colHeadHeight
      }
      viewport?.bounds = availR
      vsb?.also {
        it.setLocation(availR.x + availR.width - BAR_SIZE, availR.y)
        it.setSize(BAR_SIZE, availR.height - BAR_SIZE)
      }
      hsb?.also {
        it.setLocation(availR.x, availR.y + availR.height - BAR_SIZE)
        it.setSize(availR.width, BAR_SIZE)
      }
    }
  }

  companion object {
    private const val BAR_SIZE = 5
  }
}

private class InvisibleButton : JButton() {
  override fun getPreferredSize() = Dimension()
}

private class OverlappedScrollBarUI : BasicScrollBarUI() {
  override fun createDecreaseButton(orientation: Int) = InvisibleButton()

  override fun createIncreaseButton(orientation: Int) = InvisibleButton()

  override fun paintTrack(
    g: Graphics,
    c: JComponent,
    r: Rectangle,
  ) {
    // empty paint
  }

  override fun paintThumb(
    g: Graphics,
    c: JComponent,
    r: Rectangle,
  ) {
    if (c.isEnabled && !r.isEmpty) {
      val g2 = g.create() as? Graphics2D ?: return
      g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON,
      )
      g2.paint = DEFAULT_COLOR
      g2.fillRect(r.x, r.y, r.width - 1, r.height - 1)
      g2.dispose()
    }
  }

  companion object {
    private val DEFAULT_COLOR = Color(0xAA_16_32_64.toInt(), true)
  }
}

private class HorizontalScrollLayerUI : LayerUI<JScrollPane>() {
  private var isDragging = false

  override fun installUI(c: JComponent) {
    super.installUI(c)
    (c as? JLayer<*>)?.layerEventMask = AWTEvent.MOUSE_EVENT_MASK or
      AWTEvent.MOUSE_MOTION_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK
  }

  override fun uninstallUI(c: JComponent) {
    (c as? JLayer<*>)?.layerEventMask = 0
    super.uninstallUI(c)
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JScrollPane>,
  ) {
    val hsb = l.view.horizontalScrollBar
    when (e.id) {
      MouseEvent.MOUSE_ENTERED -> hsb.isVisible = true

      MouseEvent.MOUSE_EXITED -> if (!isDragging) {
        hsb.isVisible = false
      }

      MouseEvent.MOUSE_RELEASED -> if (isDragging) {
        isDragging = false
        hsb.isVisible = false
      }
    }
  }

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JScrollPane>,
  ) {
    if (e.id == MouseEvent.MOUSE_DRAGGED) {
      isDragging = true
    }
  }

  override fun processMouseWheelEvent(
    e: MouseWheelEvent,
    l: JLayer<out JScrollPane>,
  ) {
    val scroll = l.view
    val hsb = scroll.horizontalScrollBar
    val viewport = scroll.viewport
    val vp = viewport.viewPosition
    vp.translate(hsb.blockIncrement * e.wheelRotation, 0)
    viewport.viewPosition = vp
  }
}

open class ClippedTitleTabbedPane : JTabbedPane() {
  private val tabInsets = UIManager.getInsets("TabbedPane.tabInsets")
    ?: getSynthTabInsets()
  private val tabAreaInsets = UIManager.getInsets("TabbedPane.tabAreaInsets")
    ?: getSynthTabAreaInsets()

  private fun getSynthTabInsets(): Insets {
    val region = Region.TABBED_PANE_TAB
    val style = SynthLookAndFeel.getStyle(this, region)
    val ctx = SynthContext(this, region, style, SynthConstants.ENABLED)
    return style.getInsets(ctx, null)
  }

  private fun getSynthTabAreaInsets(): Insets {
    val region = Region.TABBED_PANE_TAB_AREA
    val style = SynthLookAndFeel.getStyle(this, region)
    val ctx = SynthContext(this, region, style, SynthConstants.ENABLED)
    return style.getInsets(ctx, null)
  }

  override fun updateUI() {
    val key = "TabbedPane.tabAreaInsets"
    UIManager.put(key, null) // uninstall
    super.updateUI()
    val tabIns = UIManager.getInsets("TabbedPane.tabInsets") ?: getSynthTabInsets()
    val tabAreaIns = UIManager.getInsets(key) ?: getSynthTabAreaInsets()
    val fm = getFontMetrics(font)
    val btnSz = 20
    val tih = btnSz - fm.height - tabIns.top - tabIns.bottom - tabAreaIns.bottom
    val ins = Insets(
      tabAreaIns.top.coerceAtLeast(tih),
      tabAreaIns.left,
      tabAreaIns.bottom,
      tabAreaIns.left + btnSz,
    )
    UIManager.put(key, ins)
    super.updateUI() // reinstall
  }

  override fun getAlignmentX() = LEFT_ALIGNMENT

  override fun getAlignmentY() = TOP_ALIGNMENT

  override fun doLayout() {
    val tabCount = tabCount
    if (tabCount == 0 || !isVisible) {
      super.doLayout()
      return
    }
    val tabIns = tabInsets
    val tabAreaIns = tabAreaInsets
    val ins = insets
    val tabPlacement = getTabPlacement()
    val areaWidth = width - tabAreaIns.left - tabAreaIns.right - ins.left - ins.right
    val isSide = tabPlacement == LEFT || tabPlacement == RIGHT
    var tabWidth = if (isSide) areaWidth / 4 else areaWidth / tabCount
    val gap = if (isSide) 0 else areaWidth - tabWidth * tabCount

    // "3" is magic number @see BasicTabbedPaneUI#calculateTabWidth
    tabWidth -= tabIns.left + tabIns.right + 3
    updateAllTabWidths(tabWidth, gap)

    super.doLayout()
  }

  override fun insertTab(
    title: String?,
    icon: Icon?,
    c: Component?,
    tip: String?,
    index: Int,
  ) {
    super.insertTab(title, icon, c, tip ?: title, index)
    setTabComponentAt(index, JLabel(title, icon, CENTER))
  }

  private fun updateAllTabWidths(
    tabWidth: Int,
    gap: Int,
  ) {
    for (i in 0..<tabCount) {
      val tab = getTabComponentAt(i)
      if (tab is JComponent) {
        val d = tab.getPreferredSize()
        d.width = if (i < gap) tabWidth + 1 else tabWidth
        tab.preferredSize = d
      }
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
