package example

import java.awt.*
import javax.swing.*
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreeModel

fun createUI(): Component {
  val tree = object : JTree(makeModel()) {
    override fun getScrollableTracksViewportWidth() = true

    override fun updateUI() {
      super.updateUI()
      setCellRenderer(TableOfContentsTreeCellRenderer())
      border = BorderFactory.createTitledBorder("TreeCellRenderer")
    }
  }
  tree.isRootVisible = false

  val tree2 = TableOfContentsTree(makeModel())
  tree2.isRootVisible = false

  val s1 = JScrollPane(tree)
  val s2 = JScrollPane(tree2)
  val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, s1, s2).also {
    it.resizeWeight = .5
  }

  return JPanel(BorderLayout()).also {
    it.add(split)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeModel(): DefaultTreeModel {
  val root = DefaultMutableTreeNode("root")
  val s0 = DefaultMutableTreeNode(TableOfContents("1. Introduction", 1))
  root.add(s0)
  val s1 = DefaultMutableTreeNode(TableOfContents("2. Chapter", 1)).also {
    it.add(DefaultMutableTreeNode(TableOfContents("2.1. Section", 2)))
    it.add(DefaultMutableTreeNode(TableOfContents("2.2. Section", 4)))
    it.add(DefaultMutableTreeNode(TableOfContents("2.3. Section", 8)))
  }
  root.add(s1)
  val s2 = DefaultMutableTreeNode(TableOfContents("3. Chapter", 10)).also {
    it.add(DefaultMutableTreeNode(TableOfContents("ddd", 12)))
    it.add(DefaultMutableTreeNode(TableOfContents("eee", 24)))
    it.add(DefaultMutableTreeNode(TableOfContents("fff", 38)))
  }
  root.add(s2)
  return DefaultTreeModel(root)
}

private data class TableOfContents(
  val title: String,
  val page: Int,
) {
  override fun toString() = title
}

private class TableOfContentsTreeCellRenderer : DefaultTreeCellRenderer() {
  private var pageNumber = -1
  private var baseline = 0
  private var leaderStart = 0

  // The following x coordinates are in the JTree coordinate system
  private var leaderEnd = 0
  private var rightEdge = 0
  private var isSynth = false
  private val renderer = object : JPanel(BorderLayout()) {
    override fun paintComponent(g: Graphics) {
      super.paintComponent(g)
      if (pageNumber >= 0) {
        drawLeader(g, x, if (isSynth) foreground else getTextNonSelectionColor())
      }
    }

    override fun getPreferredSize(): Dimension {
      val d = super.getPreferredSize()
      d.width = Short.MAX_VALUE.toInt()
      return d
    }
  }

  override fun updateUI() {
    super.updateUI()
    isSynth = ui.javaClass.name.contains("Synth")
    if (isSynth) {
      setBackgroundSelectionColor(Color(0x0, true))
    }
  }

  // The renderer panel is placed at the node location (offsetX), so convert
  // the x coordinates from the JTree coordinate system to the panel's one
  private fun drawLeader(
    g: Graphics,
    offsetX: Int,
    color: Color,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    val str = pageNumber.toString()
    val right = rightEdge - offsetX
    g2.color = color
    g2.drawString(str, right - g2.fontMetrics.stringWidth(str), baseline)
    g2.stroke = LEADER
    g2.drawLine(leaderStart, baseline, leaderEnd - offsetX, baseline)
    g2.dispose()
  }

  override fun getTreeCellRendererComponent(
    tree: JTree,
    value: Any?,
    selected: Boolean,
    expanded: Boolean,
    leaf: Boolean,
    row: Int,
    hasFocus: Boolean,
  ): Component {
    val c = super.getTreeCellRendererComponent(
      tree,
      value,
      selected,
      expanded,
      leaf,
      row,
      hasFocus,
    )
    val toc = (value as? DefaultMutableTreeNode)?.userObject
    return if (c is JLabel && toc is TableOfContents) {
      getTocRenderer(c, tree, toc)
    } else {
      pageNumber = -1
      c
    }
  }

  private fun getTocRenderer(
    c: JLabel,
    tree: JTree,
    toc: TableOfContents,
  ): Component {
    renderer.removeAll()
    renderer.add(c, BorderLayout.WEST)
    // Use the same font as the node to measure and draw the page number
    renderer.font = c.font
    if (isSynth) {
      renderer.foreground = c.foreground
    }
    val gap = c.iconTextGap
    val d = c.preferredSize
    if (tree.isFixedRowHeight) {
      d.height = tree.rowHeight
    }
    pageNumber = toc.page
    baseline = c.getBaseline(d.width, d.height)
    leaderStart = d.width + gap
    // Exclude the tree insets (e.g. TitledBorder) so that the page number
    // does not overlap the border
    rightEdge = tree.width - tree.insets.right - gap
    val pageNumMaxWidth = c.getFontMetrics(c.font).stringWidth("000")
    leaderEnd = rightEdge - pageNumMaxWidth - gap
    renderer.isOpaque = false
    return renderer
  }

  companion object {
    private val LEADER = BasicStroke(
      1f,
      BasicStroke.CAP_BUTT,
      BasicStroke.JOIN_MITER,
      1f,
      floatArrayOf(1f),
      0f,
    )
  }
}

private class TableOfContentsTree(
  model: TreeModel?,
) : JTree(model) {
  private var isSynth = false

  override fun updateUI() {
    super.updateUI()
    border = BorderFactory.createTitledBorder("JTree#paintComponent(...)")
    isSynth = ui.javaClass.name.contains("Synth")
  }

  override fun paintComponent(g: Graphics) {
    // Clear the whole area, since the leaders and page numbers are drawn
    // outside the node bounds
    g.color = background
    g.fillRect(0, 0, width, height)
    super.paintComponent(g)
    val rect = visibleRect
    // Only the rows within the visible area need to be painted
    val firstRow = getClosestRowForLocation(rect.x, rect.y)
    val lastRow = getClosestRowForLocation(rect.x, rect.y + rect.height - 1)
    val tcr = getCellRenderer() as? DefaultTreeCellRenderer
    if (firstRow < 0 || tcr == null) {
      return
    }
    val g2 = g.create() as? Graphics2D ?: return
    val pageNumMaxWidth = g2.fontMetrics.stringWidth("000")
    val maxX = SwingUtilities.calculateInnerArea(this, null).maxX.toInt()
    for (i in firstRow..lastRow) {
      val r = getRowBounds(i)
      if (rect.intersects(r)) {
        drawLeader(g2, tcr, pageNumMaxWidth, maxX, i)
      }
    }
    g2.dispose()
  }

  private fun drawLeader(
    g2: Graphics2D,
    tcr: DefaultTreeCellRenderer,
    pageNumMaxWidth: Int,
    maxX: Int,
    row: Int,
  ) {
    val node = getPathForRow(row).lastPathComponent as? DefaultMutableTreeNode
    val r = getRowBounds(row)
    (node?.userObject as? TableOfContents)?.also {
      val pageNumber = it.page.toString()
      g2.paint = getPageNumberColor(row, tcr)
      val x1 = maxX - g2.fontMetrics.stringWidth(pageNumber)
      val y = r.y + ((tcr as? Component)?.getBaseline(r.width, r.height) ?: 0)
      g2.drawString(pageNumber, x1, y)
      val gap = 5
      val x2 = maxX - pageNumMaxWidth
      val s = g2.stroke
      g2.stroke = LEADER
      g2.drawLine(r.x + r.width + gap, y, x2 - gap, y)
      g2.stroke = s
    }
  }

  private fun getPageNumberColor(
    row: Int,
    tcr: DefaultTreeCellRenderer,
  ) = if (isSynth && isRowSelected(row)) tcr.textSelectionColor else foreground

  companion object {
    private val LEADER = BasicStroke(
      1f,
      BasicStroke.CAP_BUTT,
      BasicStroke.JOIN_MITER,
      1f,
      floatArrayOf(1f),
      0f,
    )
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
