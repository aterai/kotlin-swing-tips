package example

import java.awt.*
import java.text.ParseException
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.chrono.ChronoLocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalUnit
import java.util.Calendar
import java.util.Date
import javax.swing.*
import javax.swing.JSpinner.DateEditor
import javax.swing.JSpinner.DefaultEditor
import javax.swing.text.DefaultFormatterFactory
import javax.swing.text.InternationalFormatter

fun createUI(): Component {
  val cal = Calendar.getInstance()
  cal.clear(Calendar.MILLISECOND)
  cal.clear(Calendar.SECOND)
  cal.clear(Calendar.MINUTE)
  cal[Calendar.HOUR_OF_DAY] = 0
  val date = cal.time
  cal.add(Calendar.DATE, -2)
  val start = cal.time
  cal.add(Calendar.DATE, 9)
  val end = cal.time

  val info = JTextArea()
  info.appendLog(date, start, end)

  val dateFormat = "yyyy/MM/dd"
  val spinner0 = JSpinner(SpinnerDateModel(date, start, end, Calendar.DAY_OF_MONTH))
  spinner0.editor = DateEditor(spinner0, dateFormat)
  // Truncate the time because JSpinner.DateEditor("yyyy/MM/dd") commits midnight,
  // which would otherwise be earlier than the start value on the first day
  val d = LocalDateTime.now(ZoneId.systemDefault()).truncatedTo(ChronoUnit.DAYS)
  val s = d.minusDays(2)
  val e = d.plusDays(7)
  info.appendLog(d, s, e)

  val m = SpinnerDateModel(toDate(d), toDate(s), toDate(e), Calendar.DAY_OF_MONTH)
  val spinner1 = JSpinner(m)
  spinner1.editor = DateEditor(spinner1, dateFormat)

  val spinner2 = JSpinner(SpinnerLocalDateTimeModel(d, s, e, ChronoUnit.DAYS))
  val formatter = DateTimeFormatter.ofPattern(dateFormat)
  spinner2.editor = LocalDateTimeEditor(spinner2, formatter)

  val p = JPanel(GridLayout(0, 1))
  p.add(createTitledPanel("SpinnerDateModel", spinner0))
  p.add(createTitledPanel("SpinnerDateModel / toInstant", spinner1))
  p.add(createTitledPanel("SpinnerLocalDateTimeModel", spinner2))

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(info))
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun JTextArea.appendLog(
  value: Any,
  start: Any,
  end: Any,
) {
  append("$value\n")
  append("$start\n")
  append("$end\n")
}

private fun toDate(localDateTime: LocalDateTime) =
  Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant())

private fun createTitledPanel(
  title: String,
  cmp: Component,
): Component {
  val p = JPanel(GridBagLayout())
  p.border = BorderFactory.createTitledBorder(title)
  val c = GridBagConstraints()
  c.weightx = 1.0
  c.fill = GridBagConstraints.HORIZONTAL
  c.insets = Insets(5, 5, 5, 5)
  p.add(cmp, c)
  return p
}

private class SpinnerLocalDateTimeModel(
  value: ChronoLocalDateTime<*>?,
  start: Comparable<ChronoLocalDateTime<*>?>,
  end: Comparable<ChronoLocalDateTime<*>?>,
  temporalUnit: TemporalUnit,
) : AbstractSpinnerModel() {
  var start: Comparable<ChronoLocalDateTime<*>>
    private set
  var end: Comparable<ChronoLocalDateTime<*>>
    private set
  var localDateTime: ChronoLocalDateTime<*>
    private set
  private var temporalUnit: TemporalUnit

  init {
    localDateTime = value ?: throw IllegalArgumentException("value is null")
    this.start = start
    this.end = end
    this.temporalUnit = temporalUnit
  }

  override fun getNextValue(): Any? {
    val next = localDateTime.plus(1, temporalUnit)
    return if (end >= next) next else null
  }

  override fun getPreviousValue(): Any? {
    val prev = localDateTime.minus(1, temporalUnit)
    return if (start <= prev) prev else null
  }

  override fun getValue() = localDateTime

  override fun setValue(value: Any?) {
    require(value is ChronoLocalDateTime<*>) { "illegal value" }
    if (value != localDateTime) {
      localDateTime = value
      fireStateChanged()
    }
  }
}

private class LocalDateTimeEditor(
  spinner: JSpinner,
  private val dateTimeFormatter: DateTimeFormatter,
) : DefaultEditor(spinner) {
  val model = spinner.model as? SpinnerLocalDateTimeModel
    ?: throw IllegalArgumentException("model not a SpinnerLocalDateTimeModel")

  init {
    val formatter = LocalDateTimeFormatter()
    // Initialize here instead of EventQueue.invokeLater so that pack() uses
    // the correct columns and format
    formatter.valueClass = LocalDateTime::class.java
    val ftf = textField
    runCatching {
      val minString = formatter.valueToString(model.start)
      val maxString = formatter.valueToString(model.end)
      ftf.columns = minString.length.coerceAtLeast(maxString.length)
    }.onFailure {
      UIManager.getLookAndFeel().provideErrorFeedback(ftf)
    }
    ftf.horizontalAlignment = SwingConstants.LEFT
    ftf.isEditable = true
    ftf.formatterFactory = DefaultFormatterFactory(formatter)
  }

  private inner class LocalDateTimeFormatter :
    InternationalFormatter(
      dateTimeFormatter.toFormat(),
    ) {
    override fun valueToString(value: Any?) =
      (value as? TemporalAccessor)?.let { dateTimeFormatter.format(it) } ?: ""

    @Throws(ParseException::class)
    override fun stringToValue(text: String): Any {
      val m = model
      val value = parseDateTime(m.localDateTime, text)
      if (isOutOfRange(value, m)) {
        throw ParseException("$text is out of range", 0)
      }
      return value
    }

    @Throws(ParseException::class)
    private fun parseDateTime(base: ChronoLocalDateTime<*>, text: String) = try {
      adjustFields(base, dateTimeFormatter.parse(text))
    } catch (ex: DateTimeParseException) {
      throw ParseException(ex.message, ex.errorIndex).apply { initCause(ex) }
    } catch (ex: DateTimeException) {
      // e.g. the pattern "MM/dd" and the text "02/29" in a non-leap year
      throw ParseException(ex.message, 0).apply { initCause(ex) }
    }

    // @see https://tips4java.wordpress.com/2015/04/09/temporal-spinners/
    private fun adjustFields(
      base: ChronoLocalDateTime<*>,
      parsed: TemporalAccessor,
    ): ChronoLocalDateTime<*> {
      var value = base
      // ChronoField is declared roughly from the smallest unit to the largest, so iterate
      // in reverse to set the year and month before the day. Otherwise, setting the day
      // to 31 while the current month is February throws a DateTimeException.
      for (field in ChronoField.entries.reversed()) {
        if (field.isSupportedBy(value) && parsed.isSupported(field)) {
          value = field.adjustInto(value, parsed.getLong(field))
        }
      }
      return value
    }

    private fun isOutOfRange(
      value: ChronoLocalDateTime<*>,
      m: SpinnerLocalDateTimeModel,
    ) = m.start > value || m.end < value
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
