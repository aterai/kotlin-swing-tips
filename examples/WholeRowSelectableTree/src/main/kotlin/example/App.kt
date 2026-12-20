package example

import java.awt.*
import java.awt.event.MouseEvent
import java.awt.event.MouseListener
import javax.swing.*
import javax.swing.plaf.basic.BasicTreeUI
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.TreePath

fun createUI(): Component {
  UIManager.put("Tree.paintLines", true)
  UIManager.put("Tree.repaintWholeRow", true)
  UIManager.put("Tree.hash", Color.DARK_GRAY)

  val tree = object : JTree() {
    override fun updateUI() {
      super.updateUI()
      setUI(WholeRowSelectableTreeUI())
    }
  }

  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())

  return JPanel(GridLayout(1, 0)).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.add(JScrollPane(JTree()))
    it.add(JScrollPane(tree))
    it.preferredSize = Dimension(320, 240)
  }
}

private class WholeRowSelectableTreeUI : BasicTreeUI() {
  override fun paint(
    g: Graphics,
    c: JComponent,
  ) {
    // @see javax/swing/plaf/synth/SynthTreeUI#paint(SynthContext ctx, Graphics g)
    val paintBounds = g.clipBounds
    val insets = tree.insets
    val initialPath = getClosestPathForLocation(tree, 0, paintBounds.y)
    if (initialPath == null || treeState.getVisiblePathsFrom(initialPath) == null) {
      paintDropLine(g)
      return
    }

    drawingCache.clear()

    // Pass 1: Draw row contents (whole-row selection background and renderer)
    forEachVisibleRow(
      paintBounds,
      initialPath,
    ) { bounds, path, row, expanded, beenExpanded, leaf ->
      paintRow(g, paintBounds, insets, bounds, path, row, expanded, beenExpanded, leaf)
    }

    // Pass 2: Draw connecting lines and expand/collapse controls over the selection background
    paintTreeStructure(g, paintBounds, insets, initialPath)

    paintDropLine(g)
    rendererPane.removeAll()
    drawingCache.clear()
  }

  /**
   * Iterates over the visible rows that intersect the paint bounds, starting from initialPath.
   */
  @Suppress("LoopWithTooManyJumpStatements")
  private fun forEachVisibleRow(
    paintBounds: Rectangle,
    initialPath: TreePath,
    visitor: RowVisitor,
  ) {
    val paintingEnum = treeState.getVisiblePathsFrom(initialPath) ?: return
    var row = treeState.getRowForPath(initialPath)
    val endY = paintBounds.y + paintBounds.height
    val treeModel = tree.model
    while (paintingEnum.hasMoreElements()) {
      val path = paintingEnum.nextElement() ?: break
      val bounds = getPathBounds(tree, path) ?: break
      val isLeaf = treeModel.isLeaf(path.lastPathComponent)
      val isExpanded = !isLeaf && treeState.getExpandedState(path)
      val hasBeenExpanded = !isLeaf && tree.hasBeenExpanded(path)
      visitor.visit(bounds, path, row, isExpanded, hasBeenExpanded, isLeaf)
      if (bounds.y + bounds.height >= endY) {
        break
      }
      row++
    }
  }

  private fun paintTreeStructure(
    g: Graphics,
    paintBounds: Rectangle,
    insets: Insets,
    initialPath: TreePath,
  ) {
    // Draw the vertical lines of the ancestors of the first painted row and cache them
    var parentPath = initialPath.parentPath
    while (parentPath != null) {
      paintVerticalPartOfLeg(g, paintBounds, insets, parentPath)
      drawingCache[parentPath] = true
      parentPath = parentPath.parentPath
    }
    forEachVisibleRow(
      paintBounds,
      initialPath,
    ) { bounds, path, row, expanded, beenExpanded, leaf ->
      paintHorizontalLinesAndControls(
        g,
        paintBounds,
        insets,
        bounds,
        path,
        row,
        expanded,
        beenExpanded,
        leaf,
      )
    }
  }

  @Suppress("LongParameterList")
  private fun paintHorizontalLinesAndControls(
    g: Graphics,
    paintBounds: Rectangle,
    insets: Insets,
    bounds: Rectangle,
    path: TreePath,
    row: Int,
    isExpanded: Boolean,
    hasBeenExpanded: Boolean,
    isLeaf: Boolean,
  ) {
    val parentPath = path.parentPath
    if (parentPath != null) {
      // Draw the vertical line of the parent only once
      if (drawingCache[parentPath] == null) {
        paintVerticalPartOfLeg(g, paintBounds, insets, parentPath)
        drawingCache[parentPath] = true
      }
      paintHorizontalPartOfLeg(
        g,
        paintBounds,
        insets,
        bounds,
        path,
        row,
        isExpanded,
        hasBeenExpanded,
        isLeaf,
      )
    } else if (tree.isRootVisible && row == 0) {
      paintHorizontalPartOfLeg(
        g,
        paintBounds,
        insets,
        bounds,
        path,
        row,
        isExpanded,
        hasBeenExpanded,
        isLeaf,
      )
    }

    if (shouldPaintExpandControl(path, row, isExpanded, hasBeenExpanded, isLeaf)) {
      paintExpandControl(
        g,
        paintBounds,
        insets,
        bounds,
        path,
        row,
        isExpanded,
        hasBeenExpanded,
        isLeaf,
      )
    }
  }

  // @see javax/swing/plaf/basic/BasicTreeUI#paintRow(...)
  override fun paintRow(
    g: Graphics,
    clipBounds: Rectangle,
    insets: Insets,
    bounds: Rectangle,
    path: TreePath,
    row: Int,
    isExpanded: Boolean,
    hasBeenExpanded: Boolean,
    isLeaf: Boolean,
  ) {
    val isSelected = tree.isRowSelected(row)
    val fullWidth = tree.width

    // While editing, only the row background is painted (the editor component paints itself)
    if (editingComponent != null && editingRow == row) {
      if (isSelected) {
        fillRowBackground(g, bounds, fullWidth, Color.PINK)
      }
      return
    }

    val renderer = currentCellRenderer.getTreeCellRendererComponent(
      tree,
      path.lastPathComponent,
      isSelected,
      isExpanded,
      isLeaf,
      row,
      false,
    )

    // Draw the selection highlight across the full width of the row
    if (isSelected) {
      fillRowBackground(g, bounds, fullWidth, getBackgroundSelectionColor(renderer))
    }

    rendererPane.paintComponent(
      g,
      renderer,
      tree,
      bounds.x,
      bounds.y,
      bounds.width,
      bounds.height,
      true,
    )

    // Draw the focus indicator border across the full width of the row
    val borderColor = UIManager.getColor("Tree.selectionBorderColor")
    if (borderColor != null && tree.hasFocus() && leadSelectionRow == row) {
      g.color = borderColor
      g.drawRect(0, bounds.y, fullWidth - 1, bounds.height - 1)
    }
  }

  override fun createMouseListener(): MouseListener = object : MouseHandler() {
    override fun mousePressed(e: MouseEvent) {
      super.mousePressed(convertMouseEvent(e))
    }

    override fun mouseReleased(e: MouseEvent) {
      super.mouseReleased(convertMouseEvent(e))
    }

    override fun mouseDragged(e: MouseEvent) {
      super.mouseDragged(convertMouseEvent(e))
    }
  }

  /**
   * Converts mouse coordinates so that clicks outside the node label (but within the row)
   * are treated as clicks on the node itself.
   */
  @Suppress("ReturnCount")
  private fun convertMouseEvent(e: MouseEvent): MouseEvent {
    if (!tree.isEnabled || !SwingUtilities.isLeftMouseButton(e) || e.isConsumed) {
      return e
    }
    val x = e.x
    val y = e.y
    val path = getClosestPathForLocation(tree, x, y)
    if (path == null || isLocationInExpandControl(path, x, y)) {
      return e
    }
    val bounds = getPathBounds(tree, path) ?: return e
    // Clicks on the node itself or outside the row (e.g., below the last row) are not converted
    val rowBounds = Rectangle(0, bounds.y, tree.width, bounds.height)
    if (bounds.contains(x, y) || !rowBounds.contains(x, y)) {
      return e
    }
    // Move the mouse x-coordinate to the center of the node bounds to trigger selection.
    // Only extended modifiers are allowed in the MouseEvent constructor.
    return MouseEvent(
      e.component,
      e.id,
      e.getWhen(),
      e.modifiersEx,
      bounds.centerX.toInt(),
      y,
      e.clickCount,
      e.isPopupTrigger,
      e.button,
    )
  }

  /**
   * A callback invoked for each visible row painted by the tree.
   */
  private fun interface RowVisitor {
    @Suppress("LongParameterList")
    fun visit(
      bounds: Rectangle,
      path: TreePath,
      row: Int,
      isExpanded: Boolean,
      hasBeenExpanded: Boolean,
      isLeaf: Boolean,
    )
  }

  companion object {
    private fun fillRowBackground(
      g: Graphics,
      bounds: Rectangle,
      width: Int,
      color: Color,
    ) {
      val oldColor = g.color
      g.color = color
      g.fillRect(0, bounds.y, width, bounds.height)
      g.color = oldColor
    }

    private fun getBackgroundSelectionColor(c: Component) =
      if (c is DefaultTreeCellRenderer) {
        c.backgroundSelectionColor
      } else {
        Color.LIGHT_GRAY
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
