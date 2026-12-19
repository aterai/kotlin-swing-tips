package example

import java.awt.*
import java.time.LocalDateTime
import java.time.ZoneId
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.text.Position

// Rows whose text starts with this prefix (not indented) are headers.
private const val HEADER_PREFIX = "0"

fun createUI() = JPanel(GridLayout(1, 2)).also {
  UIManager.put("ScrollBar.minimumThumbSize", Dimension(12, 20))
  UIManager.put("List.lockToPositionOnScroll", false)
  val model = createModel()
  it.add(createScrollPane(createList(model)))
  it.add(JLayer(createScrollPane(createList(model)), StickyLayerUI()))
  it.preferredSize = Dimension(320, 240)
}

private fun createModel(): ListModel<String> {
  val model = DefaultListModel<String>()
  val now = LocalDateTime.now(ZoneId.systemDefault())
  for (i in 0..99) {
    val indent = if (i % 10 == 0) "" else "    "
    model.addElement("%s%04d: %s".format(indent, i, now))
  }
  return model
}

private fun createList(m: ListModel<String>): Component {
  val list = JList(m)
  list.fixedCellHeight = 32
  return list
}

private fun createScrollPane(c: Component) = object : JScrollPane(c) {
  override fun updateUI() {
    super.updateUI()
    setVerticalScrollBarPolicy(VERTICAL_SCROLLBAR_ALWAYS)
    setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER)
    getVerticalScrollBar().unitIncrement = 4
  }
}

private class StickyLayerUI : LayerUI<JScrollPane>() {
  private val renderer = JPanel()

  // The header indices are computed while painting, so the sticky header
  // stays in sync with every kind of scrolling (mouse wheel, scroll bar,
  // keyboard, etc.) without listening to the mouse events.
  override fun paint(g: Graphics, c: JComponent) {
    super.paint(g, c)
    val list = getList(c)
    val firstVisibleIdx = list?.firstVisibleIndex ?: -1
    if (list != null && firstVisibleIdx >= 0) {
      paintHeader(g, c, list, firstVisibleIdx)
    }
  }

  private fun paintHeader(
    g: Graphics,
    c: JComponent,
    list: JList<*>,
    firstVisibleIdx: Int,
  ) {
    val headerIdx = getHeaderIndex(list, firstVisibleIdx)
    val viewport = list.parent as? JViewport
    if (headerIdx < 0 || viewport == null) {
      return
    }
    val nextHeaderIdx = getNextHeaderIndex(list, firstVisibleIdx)
    val headerRect = SwingUtilities.convertRectangle(viewport.parent, viewport.bounds, c)
    headerRect.height = list.fixedCellHeight
    val g2 = g.create() as? Graphics2D ?: return
    if (firstVisibleIdx + 1 == nextHeaderIdx) {
      // The next header is pushing the current header out of the viewport,
      // so paint both headers at the positions of their cells.
      val d = headerRect.size
      val c1 = getHeaderComponent(list, headerIdx)
      val r1 = getHeaderRect(list, firstVisibleIdx, c, d)
      SwingUtilities.paintComponent(g2, c1, renderer, r1)
      val c2 = getHeaderComponent(list, nextHeaderIdx)
      val r2 = getHeaderRect(list, nextHeaderIdx, c, d)
      SwingUtilities.paintComponent(g2, c2, renderer, r2)
    } else {
      val c1 = getHeaderComponent(list, headerIdx)
      SwingUtilities.paintComponent(g2, c1, renderer, headerRect)
    }
    g2.dispose()
  }

  companion object {
    private fun getList(layer: JComponent): JList<*>? {
      val scroll = (layer as? JLayer<*>)?.view as? JScrollPane
      return scroll?.viewport?.view as? JList<*>
    }
  }
}

// JList#getNextMatch(...) also checks the start index itself,
// so a header row that is the first visible row is its own header.
// It also wraps around the end of the list, so an index found on the
// wrong side of the start index is treated as "not found".
private fun getHeaderIndex(list: JList<*>, start: Int): Int {
  val idx = list.getNextMatch(HEADER_PREFIX, start, Position.Bias.Backward)
  return if (idx <= start) idx else -1
}

private fun getNextHeaderIndex(list: JList<*>, start: Int): Int {
  val idx = list.getNextMatch(HEADER_PREFIX, start, Position.Bias.Forward)
  return if (idx >= start) idx else -1
}

private fun getHeaderRect(
  list: JList<*>,
  i: Int,
  dst: Component,
  d: Dimension,
): Rectangle {
  val r = SwingUtilities.convertRectangle(list, list.getCellBounds(i, i), dst)
  r.size = d
  return r
}

private fun <E> getHeaderComponent(list: JList<E>, idx: Int): Component {
  val value = list.model.getElementAt(idx)
  val renderer = list.cellRenderer
  val c = renderer.getListCellRendererComponent(list, value, idx, false, false)
  c.background = Color.GRAY
  c.foreground = Color.WHITE
  return c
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
