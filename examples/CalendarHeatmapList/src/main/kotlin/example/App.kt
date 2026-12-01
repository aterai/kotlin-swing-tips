package example

import java.awt.*
import java.awt.event.MouseEvent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import javax.swing.*

private val CELL_SIZE = Dimension(10, 10)
private val color = Color(0x32_C8_32)
private val activityIcons = listOf(
  ContributionIcon(Color(0xC8_C8_C8)),
  ContributionIcon(color.brighter()),
  ContributionIcon(color),
  ContributionIcon(color.darker()),
  ContributionIcon(color.darker().darker()),
)
private val today = LocalDate.now(ZoneId.systemDefault())

// Fully transparent so that the list background shows through
private val EMPTY_ICON = ContributionIcon(Color(0x0, true))
private val weekList = object : JList<Contribution>(
  CalendarViewListModel(today),
) {
  override fun updateUI() {
    cellRenderer = null
    super.updateUI()
    layoutOrientation = VERTICAL_WRAP
    visibleRowCount = DayOfWeek.entries.size // ensure 7 rows in the list
    fixedCellWidth = CELL_SIZE.width
    fixedCellHeight = CELL_SIZE.height
    val renderer = cellRenderer
    setCellRenderer { list, value, index, isSelected, cellHasFocus ->
      renderer
        .getListCellRendererComponent(
          list,
          value,
          index,
          isSelected,
          cellHasFocus,
        ).also {
          (it as? JLabel)?.icon = if (value.date.isAfter(today)) {
            EMPTY_ICON
          } else {
            activityIcons[value.activity]
          }
        }
    }
    selectionModel.selectionMode = ListSelectionModel.SINGLE_INTERVAL_SELECTION
    border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
  }

  override fun getToolTipText(e: MouseEvent): String? {
    val pt = e.point
    val index = locationToIndex(pt)
    val rect = getCellBounds(index, index)
    return if (rect?.contains(pt) == true) {
      val value = model.getElementAt(index)
      val count = if (value.activity == 0) "No" else value.activity.toString()
      "$count contribution on ${value.date}"
    } else {
      null
    }
  }
}

fun createUI(): Component {
  val font = weekList.font.deriveFont(CELL_SIZE.height - 1f)

  val box = Box.createHorizontalBox()
  box.add(makeLabel("Less", font))
  box.add(Box.createHorizontalStrut(2))
  activityIcons.forEach { icon ->
    box.add(JLabel(icon))
    box.add(Box.createHorizontalStrut(2))
  }
  box.add(makeLabel("More", font))

  val p = createListBackgroundPanel()
  p.border = BorderFactory.createEmptyBorder(10, 2, 10, 2)

  val c = GridBagConstraints()
  p.add(makeWeekCalendar(weekList, font), c)

  c.insets = Insets(10, 0, 2, 0)
  c.gridy = 1
  c.anchor = GridBagConstraints.LINE_END
  p.add(box, c)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(JTextArea()))
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.preferredSize = Dimension(320, 240)
  }
}

fun makeWeekCalendar(
  list: JList<*>,
  font: Font,
): Component {
  val locale = Locale.getDefault()
  val weekdayHeader = makeWeekdayHeader(locale, font)
  val monthHeader = makeMonthHeader(locale, font)
  return object : JScrollPane(list) {
    override fun updateUI() {
      super.updateUI()
      border = BorderFactory.createEmptyBorder()
      setColumnHeaderView(monthHeader)
      setRowHeaderView(weekdayHeader)
      verticalScrollBarPolicy = VERTICAL_SCROLLBAR_NEVER
      horizontalScrollBarPolicy = HORIZONTAL_SCROLLBAR_NEVER
      background = getListBackground()
    }
  }
}

// Use the List.background of the current LookAndFeel instead of a fixed Color.WHITE,
// so that the calendar area blends in with LookAndFeels such as Motif.
// Copy it into a plain Color (not a UIResource), otherwise SynthLookAndFeel (Nimbus)
// replaces it with its own Panel.background.
private fun getListBackground() = Color(UIManager.getColor("List.background").rgb)

private fun createListBackgroundPanel() = object : JPanel(GridBagLayout()) {
  override fun updateUI() {
    super.updateUI()
    background = getListBackground()
  }
}

private fun makeWeekdayHeader(
  locale: Locale,
  font: Font,
): Component {
  val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
  val weekModel = DefaultListModel<String>()
  for (i in DayOfWeek.entries.indices) {
    // Label only every other row (Mon, Wed, Fri in the US locale) to save space
    val isEven = i % 2 == 0
    val name = if (isEven) {
      ""
    } else {
      firstDayOfWeek.plus(i.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    }
    weekModel.addElement(name)
  }
  return JList(weekModel).also {
    it.isEnabled = false
    it.font = font
    it.layoutOrientation = JList.VERTICAL_WRAP
    it.visibleRowCount = DayOfWeek.entries.size
    it.setFixedCellHeight(CELL_SIZE.height)
  }
}

private fun makeMonthHeader(
  locale: Locale,
  font: Font,
): Component {
  val monthHeader = createListBackgroundPanel()
  val c = GridBagConstraints()
  c.gridx = 0
  while (c.gridx < CalendarViewListModel.WEEK_COUNT) {
    monthHeader.add(Box.createHorizontalStrut(CELL_SIZE.width), c) // grid guides
    c.gridx++
  }
  c.anchor = GridBagConstraints.LINE_START
  c.gridy = 1
  c.gridwidth = 3 // use 3 columns to display the name of the month
  // The last (gridwidth - 1) columns cannot hold a 3-column month label
  val max = CalendarViewListModel.WEEK_COUNT - c.gridwidth + 1
  c.gridx = 0
  while (c.gridx < max) {
    val date = weekList.model.getElementAt(c.gridx * DayOfWeek.entries.size).date
    val isFirstWeek = date.month != date.minusWeeks(1).month
    if (isFirstWeek) {
      val displayName = date.month.getDisplayName(TextStyle.SHORT, locale)
      monthHeader.add(makeLabel(displayName, font), c)
    }
    c.gridx++
  }
  return monthHeader
}

private fun makeLabel(title: String, font: Font) = JLabel(title).also {
  it.font = font
  it.isEnabled = false
}

private data class Contribution(
  val date: LocalDate,
  val activity: Int,
)

private class CalendarViewListModel(
  date: LocalDate,
) : AbstractListModel<Contribution>() {
  private val startDate: LocalDate
  private val activities: IntArray

  init {
    // 1-based day-of-week index according to the first day of week of the default locale
    val dow = date[WeekFields.of(Locale.getDefault()).dayOfWeek()]
    startDate = date.minusWeeks(WEEK_COUNT - 1L).minusDays(dow - 1L)
    // The last cell is today: (WEEK_COUNT - 1) full weeks + days elapsed in this week
    val dayCount = DayOfWeek.entries.size * (WEEK_COUNT - 1) + dow
    // Index the random activity levels by the offset from startDate instead of a Map
    activities = IntArray(dayCount) { (0..4).random() }
  }

  override fun getSize() = activities.size

  override fun getElementAt(index: Int) =
    Contribution(startDate.plusDays(index.toLong()), activities[index])

  companion object {
    const val WEEK_COUNT = 27
  }
}

private class ContributionIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    // JList#setLayoutOrientation(VERTICAL_WRAP) + SynthLookAndFeel(Nimbus, GTK) bug???
    // g2.translate(x, y)
    g2.paint = color
    g2.fillRect(0, 0, iconWidth, iconHeight)
    g2.dispose()
  }

  override fun getIconWidth() = CELL_SIZE.width - 2

  override fun getIconHeight() = CELL_SIZE.height - 2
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
