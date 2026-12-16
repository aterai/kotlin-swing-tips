package example

import java.awt.*
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellRenderer
import kotlin.math.max

val realLocalDate: LocalDate = LocalDate.now(ZoneId.systemDefault())
private val monthLabel = JLabel("", SwingConstants.CENTER)
private val monthTable = CalendarTable()
var currentLocalDate: LocalDate? = null
  private set

fun createUI(): Component {
  monthTable.setDefaultRenderer(LocalDate::class.java, CalendarTableRenderer())
  monthTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
  monthTable.cellSelectionEnabled = true
  monthTable.fillsViewportHeight = true
  val header = monthTable.tableHeader
  header.resizingAllowed = false
  header.reorderingAllowed = false
  (header.defaultRenderer as? JLabel)?.horizontalAlignment = SwingConstants.CENTER
  updateMonthView(realLocalDate)
  val prev = JButton("<")
  prev.addActionListener {
    updateMonthView(currentLocalDate?.minusMonths(1))
  }
  val next = JButton(">")
  next.addActionListener {
    updateMonthView(currentLocalDate?.plusMonths(1))
  }
  val p = JPanel(BorderLayout())
  p.add(monthLabel)
  p.add(prev, BorderLayout.WEST)
  p.add(next, BorderLayout.EAST)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(monthTable))
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.preferredSize = Dimension(320, 240)
  }
}

fun updateMonthView(localDate: LocalDate?) {
  currentLocalDate = localDate?.also {
    val formatter = DateTimeFormatter
      .ofPattern("yyyy / MM")
      .withLocale(Locale.getDefault())
    monthLabel.text = it.format(formatter)
    monthTable.model = CalendarViewTableModel(it)
  }
}

private class CalendarTable : JTable() {
  private fun adjustRowHeights(viewport: JViewport) {
    val height = viewport.extentSize.height
    val rowCount = model.rowCount
    val baseRowHeight = height / rowCount
    val remainder = height % rowCount
    for (i in 0..<rowCount) {
      val adjustedHeight = baseRowHeight + (if (i < remainder) 1 else 0)
      setRowHeight(i, max(1, adjustedHeight))
    }
  }

  override fun getScrollableTracksViewportHeight() = getParent() is JViewport

  override fun doLayout() {
    super.doLayout()
    val c = SwingUtilities.getAncestorOfClass(JViewport::class.java, this)
    if (c is JViewport) {
      adjustRowHeights(c)
    }
  }
}

private class CalendarTableRenderer : TableCellRenderer {
  private val renderer = JPanel(FlowLayout(FlowLayout.LEADING, 1, 1))
  private val label = EnclosedLabel()

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    selected: Boolean,
    focused: Boolean,
    row: Int,
    column: Int,
  ): Component {
    renderer.isOpaque = true
    renderer.removeAll()
    renderer.add(label)
    label.isOpaque = false
    val current = currentLocalDate
    if (value is LocalDate && current != null) {
      val inMonth = YearMonth.from(value) == YearMonth.from(current)
      updateEnclosedLabel(table, value, inMonth, selected)
      renderer.background = when {
        selected -> table.selectionBackground
        value.isEqual(realLocalDate) -> TODAY_BGC
        else -> getDayOfWeekColor(table, value.dayOfWeek)
      }
    }
    return renderer
  }

  private fun updateEnclosedLabel(
    table: JTable,
    d: LocalDate,
    inMonth: Boolean,
    selected: Boolean,
  ) {
    val txt = d.dayOfMonth.toString()
    label.text = if (inMonth) "<html><b>$txt" else txt
    val shape = if (inMonth) getEnclosedShape(d) else EnclosedShape.NONE
    label.enclosedShape = shape
    // The label background is only used to fill the enclosed shape
    when {
      shape == EnclosedShape.ROUNDED_RECTANGLE -> {
        label.foreground = table.background
        label.background = table.foreground
      }

      shape == EnclosedShape.ELLIPSE -> {
        label.foreground = table.background.darker()
        label.background = table.foreground.brighter()
      }

      selected -> {
        label.foreground = table.selectionForeground
      }

      else -> {
        label.foreground = if (inMonth) table.foreground else Color.GRAY
      }
    }
  }

  companion object {
    private val TODAY_BGC = Color(0xDC_FF_DC)
    private val SUNDAY_BGC = Color(0xFF_DC_DC)
    private val SATURDAY_BGC = Color(0xDC_DC_FF)

    private fun getEnclosedShape(d: LocalDate) = when {
      d.dayOfWeek == DayOfWeek.SUNDAY || isJapaneseNationalHoliday(d) -> {
        EnclosedShape.ROUNDED_RECTANGLE
      }

      d.dayOfWeek == DayOfWeek.SATURDAY -> {
        EnclosedShape.ELLIPSE
      }

      else -> {
        EnclosedShape.NONE
      }
    }

    private fun getDayOfWeekColor(table: JTable, dow: DayOfWeek) = when (dow) {
      DayOfWeek.SUNDAY -> SUNDAY_BGC
      DayOfWeek.SATURDAY -> SATURDAY_BGC
      else -> table.background
    }

    // Only the Japanese national holidays in July 2020 are supported
    private fun isJapaneseNationalHoliday(d: LocalDate) =
      LocalDate.of(2020, 7, 23) == d || LocalDate.of(2020, 7, 24) == d
  }
}

private class EnclosedLabel : JLabel("", CENTER) {
  var enclosedShape = EnclosedShape.NONE

  override fun updateUI() {
    super.updateUI()
    border = BorderFactory.createEmptyBorder(2, 0, 3, 1)
  }

  override fun getPreferredSize(): Dimension = super.getPreferredSize().also {
    it.width = 18
  }

  override fun paintComponent(g: Graphics) {
    if (enclosedShape != EnclosedShape.NONE) {
      val g2 = g.create() as? Graphics2D ?: return
      g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON,
      )
      g2.paint = background
      g2.fill(getShape())
      g2.dispose()
    }
    super.paintComponent(g)
  }

  private fun getShape(): Shape {
    val w = width - 1.0
    val h = height - 1.0
    return if (enclosedShape == EnclosedShape.ELLIPSE) {
      Ellipse2D.Double(0.0, 0.0, w, h)
    } else {
      RoundRectangle2D.Double(0.0, 0.0, w, h, 8.0, 8.0)
    }
  }
}

private enum class EnclosedShape {
  ROUNDED_RECTANGLE,
  ELLIPSE,
  NONE,
}

private class CalendarViewTableModel(
  date: LocalDate,
) : DefaultTableModel() {
  private val startDate: LocalDate
  private val weekFields = WeekFields.of(Locale.getDefault())

  init {
    val firstDayOfMonth = YearMonth.from(date).atDay(1)
    val offset = firstDayOfMonth[weekFields.dayOfWeek()] - 1
    startDate = firstDayOfMonth.minusDays(offset.toLong())
  }

  override fun getColumnClass(column: Int) = LocalDate::class.java

  override fun getColumnName(column: Int): String =
    weekFields.firstDayOfWeek
      .plus(column.toLong())
      .getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())

  override fun getRowCount() = 6

  override fun getColumnCount() = DayOfWeek.entries.size // 7

  override fun getValueAt(
    row: Int,
    column: Int,
  ): Any = startDate.plusDays(row.toLong() * columnCount + column)

  override fun isCellEditable(
    row: Int,
    column: Int,
  ) = false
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
