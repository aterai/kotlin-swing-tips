package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DragSource
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.beans.PropertyChangeEvent
import java.beans.PropertyChangeListener
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.plaf.basic.BasicButtonUI
import javax.swing.plaf.metal.MetalTabbedPaneUI

fun createUI(): Component {
  val handler = TabTransferHandler()

  val sub = DockingUtils.createTabbedPane(handler).also {
    it.addTab("Title aa", JLabel("aaa"))
    it.addTab("Title bb", JScrollPane(JTree()))
    it.addTab("Title cc", JScrollPane(JTextArea("JTextArea cc")))
  }

  val tabbedPane = DockingUtils.createTabbedPane(handler).also {
    it.addTab("JTree 00", JScrollPane(JTree()))
    it.addTab("JLabel 01", JLabel("Test"))
    it.addTab("JTable 02", JScrollPane(JTable(10, 3)))
    it.addTab("JTextArea 03", JScrollPane(JTextArea("JTextArea 03")))
    it.addTab("JLabel 04", JLabel("<html>11111111<br>13412341234123446745"))
    it.addTab("JTabbedPane 05", DockingUtils.createDockable(sub))
    it.addTab("Title 000000000000000006", JScrollPane(JTree()))
  }

  listOf(tabbedPane, sub).forEach { tabs ->
    for (i in 0..<tabs.tabCount) {
      tabs.setTabComponentAt(i, ButtonTabComponent(tabs))
    }
  }

  return JPanel(BorderLayout()).also {
    it.add(DockingUtils.createDockable(tabbedPane))
    it.preferredSize = Dimension(320, 240)
  }
}

private enum class DropZone {
  NONE,
  TAB_AREA,
  CENTER,
  NORTH,
  SOUTH,
  EAST,
  WEST,
  ;

  val isHorizontalSplit get() = this == EAST || this == WEST

  val isSplit get() = this == NORTH || this == SOUTH || isHorizontalSplit

  // The dropped tab is placed on the left or top side of the JSplitPane
  val isLeading get() = this == NORTH || this == WEST

  // Each of the two JTabbedPanes needs the minimum size after the split
  fun canSplit(content: Rectangle): Boolean {
    val length = if (isHorizontalSplit) content.width else content.height
    return isSplit && length >= MIN_SPLIT_SIZE * 2
  }

  // Returns the highlight area: the whole content area for CENTER, or the half of it
  fun getBounds(content: Rectangle): Rectangle {
    val r = Rectangle(content)
    if (isHorizontalSplit) {
      r.width /= 2
      r.x += if (this == EAST) content.width - r.width else 0
    } else if (isSplit) {
      r.height /= 2
      r.y += if (this == SOUTH) content.height - r.height else 0
    }
    return r
  }

  companion object {
    private const val EDGE_RATIO = .25
    private const val MIN_SPLIT_SIZE = 40

    // Finds the zone of the content area of a JTabbedPane that contains the point
    fun fromPoint(content: Rectangle, p: Point): DropZone {
      if (!content.contains(p)) {
        return NONE
      }
      val west = (p.x - content.x) / content.width.toDouble()
      val north = (p.y - content.y) / content.height.toDouble()
      val east = 1.0 - west
      val south = 1.0 - north
      // The nearest edge wins, so the four corners are divided by the diagonal lines
      val min = minOf(west, east, north, south)
      return when {
        min >= EDGE_RATIO -> CENTER
        min == west -> WEST
        min == east -> EAST
        min == north -> NORTH
        else -> SOUTH
      }
    }
  }
}

private class DnDTabbedPane(
  private val tabHandler: TransferHandler,
) : JTabbedPane() {
  private var handler: Handler? = null
  var dragTabIndex = -1
    private set
  var dropLocation: DropLocation? = null
    private set

  val tabAreaBounds: Rectangle
    get() {
      val tabbedRect = Rectangle(size)
      val compRect = selectedComponent?.bounds ?: Rectangle()
      val tabPlacement = getTabPlacement()
      if (isTopBottomTabPlacement(tabPlacement)) {
        tabbedRect.height -= compRect.height
        if (tabPlacement == BOTTOM) {
          tabbedRect.y += compRect.y + compRect.height
        }
      } else {
        tabbedRect.width -= compRect.width
        if (tabPlacement == RIGHT) {
          tabbedRect.x += compRect.x + compRect.width
        }
      }
      return tabbedRect
    }

  // The area other than the tab area
  val contentBounds: Rectangle
    get() {
      val r = Rectangle(size)
      // An empty JTabbedPane has no tab area
      val tabArea = if (tabCount > 0) tabAreaBounds else Rectangle()
      val tabPlacement = getTabPlacement()
      if (isTopBottomTabPlacement(tabPlacement)) {
        r.height -= tabArea.height
        r.y += if (tabPlacement == TOP) tabArea.height else 0
      } else {
        r.width -= tabArea.width
        r.x += if (tabPlacement == LEFT) tabArea.width else 0
      }
      return r
    }

  class DropLocation(
    pt: Point,
    val index: Int,
    val zone: DropZone,
  ) : TransferHandler.DropLocation(pt)

  private enum class ScrollDirection { FORWARD, BACKWARD }

  override fun updateUI() {
    removeMouseListener(handler)
    removeMouseMotionListener(handler)
    removePropertyChangeListener(handler)
    super.updateUI()
    handler = Handler().also {
      addMouseListener(it)
      addMouseMotionListener(it)
      addPropertyChangeListener(it)
    }
  }

  // The TransferHandler is not set with setTransferHandler(...) that installs a DropTarget,
  // because every drop is received by the glass pane of the parent JLayer.
  // The drag source side of TransferHandler gets it from JComponent#getTransferHandler()
  override fun getTransferHandler() = tabHandler

  private fun clickArrowButton(dir: ScrollDirection) {
    val buttons = components.filterIsInstance<JButton>()
    val index = if (dir == ScrollDirection.FORWARD) 0 else 1
    buttons.getOrNull(index)?.takeIf { it.isEnabled }?.doClick()
  }

  // Scrolls the tabs while the cursor is on either end of the tab area
  fun autoScroll(pt: Point) {
    val r = tabAreaBounds
    val backward = Rectangle(r)
    val forward = Rectangle(r)
    val arrowBoxSize = SCROLL_SIZE + BUTTON_SIZE
    if (isTopBottomTabPlacement(getTabPlacement())) {
      backward.width = SCROLL_SIZE
      forward.x += r.width - arrowBoxSize
      forward.width = arrowBoxSize
    } else { // if (tabPlacement == LEFT || tabPlacement == RIGHT) {
      backward.height = SCROLL_SIZE
      forward.y += r.height - arrowBoxSize
      forward.height = arrowBoxSize
    }
    if (backward.contains(pt)) {
      clickArrowButton(ScrollDirection.BACKWARD)
    } else if (forward.contains(pt)) {
      clickArrowButton(ScrollDirection.FORWARD)
    }
  }

  fun tabDropLocationForPoint(p: Point): DropLocation {
    val count = tabCount
    return if (count == 0) {
      // An empty JTabbedPane accepts a tab anywhere
      DropLocation(p, 0, DropZone.CENTER)
    } else if (tabAreaBounds.contains(p)) {
      val idx = (0..<count).firstOrNull { getBoundsAt(it).contains(p) } ?: count
      DropLocation(p, idx, DropZone.TAB_AREA)
    } else {
      DropLocation(p, count, DropZone.fromPoint(contentBounds, p))
    }
  }

  fun updateTabDropLocation(location: DropLocation?, forDrop: Boolean) {
    val old = dropLocation
    dropLocation = location?.takeIf { forDrop }
      ?: DropLocation(Point(), -1, DropZone.NONE)
    firePropertyChange("dropLocation", old, dropLocation)
  }

  fun exportTab(dragIndex: Int, target: JTabbedPane, targetIndex: Int) {
    val cmp = getComponentAt(dragIndex)
    val title = getTitleAt(dragIndex)
    val icon = getIconAt(dragIndex)
    val toolTipText = getToolTipTextAt(dragIndex)
    val isEnabled = isEnabledAt(dragIndex)
    val oldTab = getTabComponentAt(dragIndex)
    val tab = if (oldTab is ButtonTabComponent) ButtonTabComponent(target) else oldTab

    remove(dragIndex)
    target.insertTab(title, icon, cmp, toolTipText, targetIndex)
    target.setEnabledAt(targetIndex, isEnabled)
    target.setTabComponentAt(targetIndex, tab)
    target.selectedIndex = targetIndex
    SwingUtilities.getWindowAncestor(target)?.toFront()
    target.requestFocusInWindow()
  }

  fun convertTab(prev: Int, next: Int) {
    val cmp = getComponentAt(prev)
    val tab = getTabComponentAt(prev)
    val title = getTitleAt(prev)
    val icon = getIconAt(prev)
    val toolTipText = getToolTipTextAt(prev)
    val isEnabled = isEnabledAt(prev)
    val tgtIndex = if (prev > next) next else next - 1
    remove(prev)
    insertTab(title, icon, cmp, toolTipText, tgtIndex)
    setEnabledAt(tgtIndex, isEnabled)
    // When you drag and drop a disabled tab, it finishes enabled and selected.
    // pointed out by dlorde
    if (isEnabled) {
      selectedIndex = tgtIndex
    }
    // I have a component in all tabs (JLabel with an X to close the tab)
    // and when I move a tab the component disappear.
    // pointed out by Daniel Dario Morales Salas
    setTabComponentAt(tgtIndex, tab)
  }

  private inner class Handler :
    MouseAdapter(),
    PropertyChangeListener {
    private var startPt: Point? = null
    private val dragThreshold = DragSource.getDragThreshold()

    // PropertyChangeListener
    override fun propertyChange(e: PropertyChangeEvent) {
      if (e.propertyName == "dropLocation") {
        repaint()
      }
    }

    // MouseListener
    override fun mousePressed(e: MouseEvent) {
      val src = e.component as? DnDTabbedPane ?: return
      val tabPt = e.point
      val idx = src.indexAtLocation(tabPt.x, tabPt.y)
      // disabled tab, null component problem.
      // pointed out by daryl. NullPointerException: i.e. addTab("Tab", null)
      val b = idx < 0 || !src.isEnabledAt(idx) || src.getComponentAt(idx) == null
      startPt = if (b) null else tabPt
    }

    override fun mouseDragged(e: MouseEvent) {
      val src = e.component as? DnDTabbedPane ?: return
      val pt = startPt ?: return
      if (pt.distance(e.point) > dragThreshold) {
        // When a tab runs rotation occurs, a tab that is not the target is dragged.
        // pointed out by Arjen
        val idx = src.indexAtLocation(pt.x, pt.y)
        val selIdx = src.selectedIndex
        val isWrapTabLayout = src.tabLayoutPolicy == WRAP_TAB_LAYOUT
        val isRotateTabRuns = src.ui !is MetalTabbedPaneUI && isWrapTabLayout
        dragTabIndex = if (isRotateTabRuns && idx != selIdx) selIdx else idx
        src.transferHandler.exportAsDrag(src, e, TransferHandler.MOVE)
        startPt = null
      }
    }
  }

  companion object {
    private const val SCROLL_SIZE = 20 // the width of the auto-scroll area
    private const val BUTTON_SIZE = 30 // XXX 30 is magic number of scroll button size

    fun isTopBottomTabPlacement(tabPlacement: Int) =
      tabPlacement == SwingConstants.TOP || tabPlacement == SwingConstants.BOTTOM
  }
}

// A drop receiver that is visible only while a tab is being dragged.
// It covers the child components that have their own DropTarget, e.g. JTextArea, JTree
private class DropGlassPane : JPanel() {
  override fun updateUI() {
    super.updateUI()
    isOpaque = false
  }

  // The glass pane of a nested JTabbedPane takes precedence over this one,
  // otherwise a tab could not be dropped on the nested JTabbedPane
  override fun contains(x: Int, y: Int) =
    super.contains(x, y) && !isNestedGlassPaneAt(x, y)

  private fun isNestedGlassPaneAt(x: Int, y: Int): Boolean {
    val view = (parent as? JLayer<*>)?.view ?: return false
    return SwingUtilities.getDeepestComponentAt(view, x, y) is DropGlassPane
  }
}

private class TabDropTargetAdapter : DropTargetAdapter() {
  private fun clearDropLocationPaint(c: Component) {
    DockingUtils.getTabbedPane(c)?.updateTabDropLocation(null, false)
    c.cursor = null
  }

  override fun drop(e: DropTargetDropEvent) {
    clearDropLocationPaint(e.dropTargetContext.component)
  }

  override fun dragExit(e: DropTargetEvent) {
    clearDropLocationPaint(e.dropTargetContext.component)
  }
}

private data class DnDTabData(
  val tabbedPane: DnDTabbedPane,
)

// What to do in TransferHandler#exportDone(...),
// recorded by TransferHandler#importData(...)
private class DockRequest(
  private val target: DnDTabbedPane,
  private val zone: DropZone,
  private val index: Int,
) {
  // Moves the dragged tab of the source JTabbedPane to the recorded drop location
  fun dock(src: DnDTabbedPane, dragIndex: Int) {
    if (zone.isSplit) {
      val tabs = DockingUtils.createTabbedPane(src.transferHandler)
      src.exportTab(dragIndex, tabs, 0)
      DockingUtils.split(target, tabs, zone)
    } else if (zone == DropZone.CENTER) {
      src.exportTab(dragIndex, target, target.tabCount)
    } else if (target == src) {
      src.convertTab(dragIndex, index)
    } else {
      src.exportTab(dragIndex, target, index)
    }
  }
}

private class TabTransferHandler : TransferHandler() {
  private val localObjectFlavor = DataFlavor(DnDTabData::class.java, "DnDTabData")
  private val pointOnScreen = Point()
  private val label = object : JLabel() {
    // Free the pixel: GHOST drag and drop, over multiple windows
    // https://free-the-pixel.blogspot.com/2010/04/ghost-drag-and-drop-over-multiple.html
    override fun contains(x: Int, y: Int) = false
  }
  private var source: DnDTabbedPane? = null
  private var request: DockRequest? = null
  private var ghost: JWindow? = null

  init {
    DragSource.getDefaultDragSource().addDragSourceMotionListener { e ->
      val pt = e.location
      pointOnScreen.location = pt
      pt.translate(5, 5) // offset
      ghost?.location = pt
    }
  }

  override fun createTransferable(c: JComponent): Transferable? {
    val src = c as? DnDTabbedPane ?: return null
    source = src
    MouseInfo.getPointerInfo()?.also { pointOnScreen.location = it.location }
    // Show the glass panes to receive the drop instead of the child components
    DockingUtils.setGlassPanesVisible(true, src.getComponentAt(src.dragTabIndex))
    return TabTransferable(src, localObjectFlavor)
  }

  override fun canImport(support: TransferSupport): Boolean {
    val c = support.component
    val src = source
    val target = DockingUtils.getTabbedPane(c)
    val isTabDrop = support.isDrop && support.isDataFlavorSupported(localObjectFlavor)
    if (!isTabDrop || src == null || target == null) {
      return false
    }
    support.dropAction = MOVE
    val pt = SwingUtilities.convertPoint(c, support.dropLocation.dropPoint, target)
    target.autoScroll(pt)
    val dl = target.tabDropLocationForPoint(pt)
    val canDrop = canDrop(src, target, dl)

    // [JDK-6700748]
    // Cursor flickering during D&D when using CellRendererPane with validation
    // https://bugs.openjdk.org/browse/JDK-6700748
    c.cursor = if (canDrop) DragSource.DefaultMoveDrop else DragSource.DefaultMoveNoDrop

    support.setShowDropLocation(canDrop)
    target.updateTabDropLocation(dl, canDrop)
    return canDrop
  }

  private fun canDrop(
    src: DnDTabbedPane,
    target: DnDTabbedPane,
    dl: DnDTabbedPane.DropLocation,
  ): Boolean {
    val dragIndex = src.dragTabIndex
    val isOther = target != src
    return when (dl.zone) {
      DropZone.TAB_AREA -> isOther || dl.index !in dragIndex..dragIndex + 1

      DropZone.CENTER -> isOther

      // Splitting a JTabbedPane with its only tab would leave an empty JTabbedPane
      else -> dl.zone.canSplit(target.contentBounds) && (isOther || src.tabCount > 1)
    }
  }

  override fun getSourceActions(c: JComponent): Int {
    val src = c as? DnDTabbedPane
    val idx = src?.dragTabIndex ?: -1
    if (src == null || idx < 0) {
      return NONE
    }
    label.icon = ImageIcon(getTabImage(src, idx))
    ghost = JWindow().also {
      it.opacity = .5f
      it.add(label)
      it.pack()
      it.isVisible = true
    }
    // COPY is for the empty file list that other applications accept,
    // a tab is always moved with MOVE inside this application
    return COPY_OR_MOVE
  }

  private fun getTabImage(tabs: JTabbedPane, index: Int): BufferedImage {
    // The visible part of the tab, a scrolled tab may stick out of the JTabbedPane
    val rect = tabs.getBoundsAt(index).intersection(Rectangle(tabs.size))
    val w = maxOf(1, rect.width)
    val h = maxOf(1, rect.height)
    val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
    val g2 = img.createGraphics()
    g2.translate(-rect.x, -rect.y)
    tabs.paint(g2)
    g2.dispose()
    return img
  }

  // The component tree is not modified here, only the request is recorded.
  // The tab is moved in exportDone(...) after the drag and drop operation is finished
  override fun importData(support: TransferSupport): Boolean {
    val target = DockingUtils.getTabbedPane(support.component)
    val dl = target?.dropLocation?.takeIf { it.zone != DropZone.NONE }
    val canImport = dl != null && support.isDataFlavorSupported(localObjectFlavor)
    if (canImport) {
      request = DockRequest(target, dl.zone, dl.index)
    }
    return canImport
  }

  override fun exportDone(c: JComponent?, data: Transferable?, action: Int) {
    DockingUtils.setGlassPanesVisible(false, null)
    ghost?.dispose()
    (c as? DnDTabbedPane)?.also { moveTab(it, action) }
    request = null
  }

  private fun moveTab(src: DnDTabbedPane, action: Int) {
    val idx = src.dragTabIndex
    // The action is NONE if the drop is canceled with the ESC key or the right click,
    // or if the tab is dropped on a place that does not accept the drop
    val isDropped = action != NONE && idx in 0..<src.tabCount
    val req = request
    if (isDropped && req != null) {
      req.dock(src, idx)
    } else if (isDropped && isOutsideWindows(pointOnScreen)) {
      // The empty file list was accepted outside all windows of this application,
      // e.g. on the desktop or on another application that accepts files
      undock(src, idx)
    }
    DockingUtils.collapseIfEmpty(src)
    src.updateTabDropLocation(null, false)
    src.repaint()
  }

  private fun isOutsideWindows(screenPt: Point) = Window
    .getWindows()
    .filter { it.isShowing }
    .none { it.bounds.contains(screenPt) }

  private fun undock(src: DnDTabbedPane, dragIndex: Int) {
    val window = SwingUtilities.getWindowAncestor(src)
    if (src.tabCount == 1 && DockingUtils.isRoot(src) && window != null) {
      // Moving the window is enough if it has only this tab
      window.location = pointOnScreen
    } else {
      val frame = JFrame()
      frame.size = src.size
      val tabs = DockingUtils.createTabbedPane(this)
      src.exportTab(dragIndex, tabs, 0)
      frame.defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
      frame.contentPane.add(DockingUtils.createDockable(tabs))
      frame.location = pointOnScreen
      frame.isVisible = true
      EventQueue.invokeLater { frame.toFront() }
    }
  }
}

private class TabTransferable(
  private val tabs: DnDTabbedPane,
  private val localObjectFlavor: DataFlavor,
) : Transferable {
  // The empty file list makes a drop outside the windows of this application succeed,
  // so that it can be distinguished from a canceled drop
  override fun getTransferDataFlavors(): Array<DataFlavor> =
    arrayOf(localObjectFlavor, DataFlavor.javaFileListFlavor)

  override fun isDataFlavorSupported(flavor: DataFlavor) =
    flavor in transferDataFlavors

  @Throws(UnsupportedFlavorException::class)
  override fun getTransferData(flavor: DataFlavor): Any = when (flavor) {
    localObjectFlavor -> DnDTabData(tabs)
    DataFlavor.javaFileListFlavor -> emptyList<Any>()
    else -> throw UnsupportedFlavorException(flavor)
  }
}

private fun descendants(parent: Container): List<Component> = parent.components
  .filterIsInstance<Container>()
  .flatMap { listOf(it) + descendants(it) }

private object DockingUtils {
  fun createTabbedPane(handler: TransferHandler) = DnDTabbedPane(handler).also {
    it.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
  }

  // Wraps the JTabbedPane in a JLayer that highlights the drop zone
  // and has a glass pane that receives the drop
  fun createDockable(tabs: DnDTabbedPane): JLayer<DnDTabbedPane> {
    val glassPane = DropGlassPane()
    glassPane.transferHandler = tabs.transferHandler
    runCatching {
      glassPane.dropTarget.addDropTargetListener(TabDropTargetAdapter())
    }.onFailure {
      it.printStackTrace()
      UIManager.getLookAndFeel().provideErrorFeedback(tabs)
    }
    val layer = JLayer(tabs, DropLocationLayerUI())
    layer.glassPane = glassPane
    glassPane.isVisible = false
    return layer
  }

  // Returns the JTabbedPane covered with the glass pane
  fun getTabbedPane(glassPane: Component): DnDTabbedPane? {
    val layer = SwingUtilities.getAncestorOfClass(JLayer::class.java, glassPane)
    return (layer as? JLayer<*>)?.view as? DnDTabbedPane
  }

  // The glass panes inside the dragged tab stay hidden,
  // because a tab cannot be moved into its own descendant JTabbedPane
  fun setGlassPanesVisible(visible: Boolean, draggedTab: Component?) {
    Window
      .getWindows()
      .flatMap { descendants(it) }
      .filterIsInstance<DropGlassPane>()
      .forEach {
        it.cursor = null
        it.isVisible = visible && !SwingUtilities.isDescendingFrom(it, draggedTab)
      }
  }

  // true if the JTabbedPane is neither split nor nested in another JTabbedPane
  fun isRoot(tabs: JTabbedPane): Boolean {
    val layer = tabs.parent
    return layer != null &&
      layer.parent !is JSplitPane &&
      SwingUtilities.getAncestorOfClass(JTabbedPane::class.java, tabs) == null
  }

  // Replaces the target JTabbedPane with a JSplitPane
  // that contains the new JTabbedPane and the target JTabbedPane
  fun split(target: DnDTabbedPane, newTabs: DnDTabbedPane, zone: DropZone) {
    val layer = target.parent
    val horizontal = zone.isHorizontalSplit
    val length = if (horizontal) layer.width else layer.height
    val sp = JSplitPane(
      if (horizontal) JSplitPane.HORIZONTAL_SPLIT else JSplitPane.VERTICAL_SPLIT,
    )
    sp.border = BorderFactory.createEmptyBorder()
    sp.resizeWeight = .5
    sp.dividerLocation = (length - sp.dividerSize) / 2
    replace(layer.parent, layer, sp)
    val newLayer = createDockable(newTabs)
    sp.leftComponent = if (zone.isLeading) newLayer else layer
    sp.rightComponent = if (zone.isLeading) layer else newLayer
    sp.revalidate()
  }

  // Removes the empty JTabbedPane:
  // its sibling takes the place of the parent JSplitPane,
  // or the empty window is disposed
  fun collapseIfEmpty(tabs: JTabbedPane) {
    val layer = tabs.parent as? JLayer<*>
    if (tabs.tabCount > 0 || layer == null) {
      return
    }
    val sp = layer.parent
    if (sp is JSplitPane) {
      val left = sp.leftComponent
      val sibling = if (left == layer) sp.rightComponent else left
      replace(sp.parent, sp, sibling)
    } else if (isRoot(tabs) && Frame.getFrames().count { it.isShowing } > 1) {
      // The last window is kept even if it is empty
      SwingUtilities.getWindowAncestor(tabs)?.dispose()
    }
  }

  private fun replace(parent: Container?, oldCmp: Component, newCmp: Component) {
    when (parent) {
      null -> return
      is JSplitPane -> replaceSplitChild(parent, oldCmp, newCmp)
      is JTabbedPane -> replaceTabContent(parent, oldCmp, newCmp)
      else -> replaceChild(parent, oldCmp, newCmp)
    }
    parent.revalidate()
    parent.repaint()
  }

  private fun replaceSplitChild(sp: JSplitPane, oldCmp: Component, newCmp: Component) {
    val loc = sp.dividerLocation
    if (sp.leftComponent == oldCmp) {
      sp.leftComponent = newCmp
    } else {
      sp.rightComponent = newCmp
    }
    sp.dividerLocation = loc
  }

  private fun replaceTabContent(tabs: JTabbedPane, oldCmp: Component, newCmp: Component) {
    val idx = tabs.indexOfComponent(oldCmp)
    if (idx >= 0) {
      tabs.setComponentAt(idx, newCmp)
      // The JTabbedPane hides the replaced component,
      // but it is still displayed as a child of the new JSplitPane after the split
      oldCmp.isVisible = true
    }
  }

  private fun replaceChild(parent: Container, oldCmp: Component, newCmp: Component) {
    val constraints = (parent.layout as? BorderLayout)?.getConstraints(oldCmp)
    val idx = parent.getComponentZOrder(oldCmp)
    parent.remove(oldCmp)
    parent.add(newCmp, constraints, idx)
  }
}

private class DropLocationLayerUI : LayerUI<DnDTabbedPane>() {
  override fun paint(g: Graphics, c: JComponent) {
    super.paint(g, c)
    val tabbedPane = (c as? JLayer<*>)?.view as? DnDTabbedPane
    val loc = tabbedPane?.dropLocation?.takeIf { it.zone != DropZone.NONE }
    val g2 = g.create()
    if (loc != null && g2 is Graphics2D) {
      paintDropLocation(g2, tabbedPane, loc)
    }
    g2.dispose()
  }

  private fun paintDropLocation(
    g2: Graphics2D,
    tabbedPane: DnDTabbedPane,
    loc: DnDTabbedPane.DropLocation,
  ) {
    if (loc.zone == DropZone.TAB_AREA) {
      // The insertion line between the tabs
      g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .5f)
      g2.paint = Color.RED
      g2.fill(getLineRect(tabbedPane, loc.index))
    } else {
      // CENTER: the whole content area, NORTH, SOUTH, EAST, WEST: the half of it
      val r = loc.zone.getBounds(tabbedPane.contentBounds)
      g2.paint = ZONE_COLOR
      g2.fill(r)
      g2.paint = ZONE_COLOR.darker()
      g2.drawRect(r.x, r.y, r.width - 1, r.height - 1)
    }
  }

  private fun getLineRect(tabbedPane: JTabbedPane, index: Int): Rectangle {
    val a = minOf(index, 1) // index == 0 ? 0 : 1
    val r = tabbedPane.getBoundsAt(a * (index - 1))
    return if (DnDTabbedPane.isTopBottomTabPlacement(tabbedPane.tabPlacement)) {
      Rectangle(r.x - LINE_SIZE / 2 + r.width * a, r.y, LINE_SIZE, r.height)
    } else {
      Rectangle(r.x, r.y - LINE_SIZE / 2 + r.height * a, r.width, LINE_SIZE)
    }
  }

  companion object {
    private const val LINE_SIZE = 3
    private val ZONE_COLOR = Color(0x64_00_64_FF, true)
  }
}

// How to Use Tabbed Panes (The Java Tutorials > ... > Using Swing Components)
// https://docs.oracle.com/javase/tutorial/uiswing/components/tabbedpane.html
private class ButtonTabComponent(
  private val tabbedPane: JTabbedPane,
) : JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)) {
  private val tabIndex get() = tabbedPane.indexOfTabComponent(this)

  init {
    val label = object : JLabel() {
      override fun getText(): String? =
        tabIndex.takeIf { it >= 0 }?.let { tabbedPane.getTitleAt(it) }

      override fun getIcon(): Icon? =
        tabIndex.takeIf { it >= 0 }?.let { tabbedPane.getIconAt(it) }
    }
    label.border = BorderFactory.createEmptyBorder(0, 0, 0, 5)

    val button = TabButton()
    val handler = TabButtonHandler()
    button.addActionListener(handler)
    button.addMouseListener(handler)

    add(label)
    add(button)
  }

  override fun updateUI() {
    super.updateUI()
    isOpaque = false
    border = BorderFactory.createEmptyBorder(2, 0, 0, 0)
  }

  private inner class TabButtonHandler :
    MouseAdapter(),
    ActionListener {
    override fun actionPerformed(e: ActionEvent) {
      val i = tabIndex
      if (i >= 0) {
        tabbedPane.remove(i)
        // Closing the last tab also removes the empty JTabbedPane
        DockingUtils.collapseIfEmpty(tabbedPane)
      }
    }

    override fun mouseEntered(e: MouseEvent) {
      (e.component as? AbstractButton)?.isBorderPainted = true
    }

    override fun mouseExited(e: MouseEvent) {
      (e.component as? AbstractButton)?.isBorderPainted = false
    }
  }
}

private class TabButton : JButton() {
  override fun updateUI() {
    // we don't want to update UI for this button
    // super.updateUI()
    setUI(BasicButtonUI())
    toolTipText = "close this tab"
    isContentAreaFilled = false
    isFocusable = false
    border = BorderFactory.createEtchedBorder()
    isBorderPainted = false
    isRolloverEnabled = true
  }

  override fun getPreferredSize() = Dimension(SIZE, SIZE)

  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    val g2 = g.create() as? Graphics2D ?: return
    g2.stroke = BasicStroke(2f)
    g2.paint = when {
      model.isPressed -> Color.BLUE
      model.isRollover -> Color.ORANGE
      else -> Color.BLACK
    }
    g2.drawLine(DELTA, DELTA, width - DELTA - 1, height - DELTA - 1)
    g2.drawLine(width - DELTA - 1, DELTA, DELTA, height - DELTA - 1)
    g2.dispose()
  }

  companion object {
    private const val SIZE = 17
    private const val DELTA = 6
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
      // Undocked windows stay open after this window is closed
      defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
      contentPane.add(createUI())
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
