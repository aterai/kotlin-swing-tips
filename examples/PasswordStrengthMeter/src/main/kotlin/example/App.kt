package example

import java.awt.*
import java.awt.geom.RoundRectangle2D
import java.util.Locale
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import kotlin.math.abs
import kotlin.math.log2

fun createUI(): Component {
  val passwordField = JPasswordField(24)
  val meter = StrengthMeter()
  val info = JLabel(" ")
  info.font = info.font.deriveFont(Font.PLAIN)

  val defaultEchoChar = passwordField.echoChar
  val showPassword = JCheckBox("Show password")
  showPassword.addActionListener {
    passwordField.echoChar = if (showPassword.isSelected) 0.toChar() else defaultEchoChar
  }

  fun updateStrength() {
    val password = passwordField.password
    try {
      val score = PasswordScorer.evaluate(password)
      meter.strength = score.strength
      info.text = if (password.isEmpty()) " " else score.toString()
    } finally {
      // Clear the copy of the password as soon as it has been evaluated
      password.fill('\u0000')
    }
  }
  passwordField.document.addDocumentListener(object : DocumentListener {
    override fun insertUpdate(e: DocumentEvent) {
      updateStrength()
    }

    override fun removeUpdate(e: DocumentEvent) {
      updateStrength()
    }

    override fun changedUpdate(e: DocumentEvent) {
      // not needed: a plain document does not fire attribute changes
    }
  })

  val p = JPanel(GridBagLayout())
  p.border = BorderFactory.createTitledBorder("Password")
  val c = GridBagConstraints()
  c.gridx = 0
  c.weightx = 1.0
  c.fill = GridBagConstraints.HORIZONTAL
  c.insets = Insets(4, 8, 4, 8)
  p.add(passwordField, c)
  p.add(meter, c)
  p.add(showPassword, c)
  p.add(info, c)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)
    it.preferredSize = Dimension(320, 240)
  }
}

enum class Strength(
  val label: String,
  val color: Color,
) {
  NONE("", Color.GRAY),
  WEAK("Weak", Color(0xE5_39_35)),
  FAIR("Fair", Color(0xFB_C0_2D)),
  GOOD("Good", Color(0x1E_88_E5)),
  STRONG("Strong", Color(0x43_A0_47)),
}

class PasswordScore(
  val strength: Strength,
  private val bits: Double,
  private val length: Int,
  private val effectiveLength: Double,
  private val poolSize: Int,
) {
  override fun toString(): String {
    val fmt = "%.1f bits (length: %d, effective: %.1f, pool: %d)"
    return String.format(Locale.ENGLISH, fmt, bits, length, effectiveLength, poolSize)
  }
}

// A simplified entropy estimate: effective length * log2(pool size)
// See also NIST SP 800-63B and zxcvbn for more realistic estimates
object PasswordScorer {
  const val MIN_LENGTH = 8
  const val FAIR_BITS = 40.0
  const val GOOD_BITS = 60.0
  const val STRONG_BITS = 80.0

  // The weight of a character that is predictable from the previous ones
  private const val PENALTY = .2
  private const val LOWER = 26
  private const val UPPER = 26
  private const val DIGIT = 10
  private const val SYMBOL = 33
  private const val OTHER = 100

  // A tiny blocklist for the demo, a real application should check a list of
  // commonly used, expected, or compromised passwords
  private val BLOCKLIST = listOf(
    "password",
    "qwerty",
    "asdfgh",
    "zxcvbn",
    "letmein",
    "welcome",
    "admin",
    "iloveyou",
    "monkey",
    "dragon",
    "football",
    "baseball",
    "sunshine",
    "princess",
    "trustno1",
    "master",
    "shadow",
    "superman",
  )

  fun evaluate(password: CharArray): PasswordScore {
    val cps = toLowerCodePoints(password)
    try {
      val length = cps.size
      val pool = poolSize(password)
      val effective = effectiveLength(cps)
      val bits = if (pool > 0) effective * log2(pool.toDouble()) else 0.0
      return PasswordScore(toStrength(length, bits), bits, length, effective, pool)
    } finally {
      cps.fill(0)
    }
  }

  private fun toStrength(length: Int, bits: Double) = when {
    length == 0 -> Strength.NONE
    length < MIN_LENGTH || bits < FAIR_BITS -> Strength.WEAK
    bits < GOOD_BITS -> Strength.FAIR
    bits < STRONG_BITS -> Strength.GOOD
    else -> Strength.STRONG
  }

  private fun toLowerCodePoints(password: CharArray): IntArray {
    val cps = IntArray(Character.codePointCount(password, 0, password.size))
    var i = 0
    var j = 0
    while (i < password.size) {
      val cp = Character.codePointAt(password, i)
      cps[j++] = Character.toLowerCase(cp)
      i += Character.charCount(cp)
    }
    return cps
  }

  private fun poolSize(password: CharArray): Int {
    var lower = false
    var upper = false
    var digit = false
    var symbol = false
    var other = false
    var i = 0
    while (i < password.size) {
      val cp = Character.codePointAt(password, i)
      when (cp) {
        in 'a'.code..'z'.code -> lower = true
        in 'A'.code..'Z'.code -> upper = true
        in '0'.code..'9'.code -> digit = true
        in ' '.code..'~'.code -> symbol = true
        else -> other = true
      }
      i += Character.charCount(cp)
    }
    return (if (lower) LOWER else 0) + (if (upper) UPPER else 0) +
      (if (digit) DIGIT else 0) + (if (symbol) SYMBOL else 0) + (if (other) OTHER else 0)
  }

  private fun effectiveLength(cps: IntArray): Double {
    val inWord = markBlocklistWords(cps)
    var total = 0.0
    var prevDelta = 0
    for (i in cps.indices) {
      val cp = cps[i]
      var weight = 1.0
      var delta = 0
      if (i > 0) {
        val prev = cps[i - 1]
        delta = if (isSequenceKind(prev, cp)) cp - prev else 0
        weight = when {
          // The rest of a blocklisted word, only its first character counts
          inWord[i] -> PENALTY

          // A repeated character: aa, 11
          cp == prev -> PENALTY

          // The third or later character of a sequence: abc, 321
          abs(delta) == 1 && delta == prevDelta -> PENALTY

          else -> 1.0
        }
      }
      prevDelta = delta
      total += weight
    }
    return total
  }

  private fun isSequenceKind(a: Int, b: Int): Boolean {
    val letters = Character.isLetter(a) && Character.isLetter(b)
    val digits = Character.isDigit(a) && Character.isDigit(b)
    return letters || digits
  }

  // Marks the characters of a blocklisted word except for its first character
  private fun markBlocklistWords(cps: IntArray): BooleanArray {
    val inWord = BooleanArray(cps.size)
    for (word in BLOCKLIST) {
      val len = word.length
      for (start in 0..cps.size - len) {
        if (matches(cps, start, word)) {
          inWord.fill(true, start + 1, start + len)
        }
      }
    }
    return inWord
  }

  private fun matches(cps: IntArray, start: Int, word: String) =
    word.indices.all { cps[start + it] == word[it].code }
}

class StrengthMeter : JPanel(GridLayout(1, LEVELS.size, 4, 0)) {
  private val segments = LEVELS.map { Segment(it) }

  var strength = Strength.NONE
    set(value) {
      field = value
      // NONE lights no segment, WEAK lights the first one, ..., STRONG lights all
      val level = value.ordinal
      segments.forEachIndexed { i, s -> s.setState(i < level, i == level - 1) }
      val text = if (value == Strength.NONE) "None" else value.label
      // In a subclass, accessibleContext refers to the protected field of
      // JComponent, which is null until getAccessibleContext() creates it
      getAccessibleContext().accessibleDescription = "Password strength: $text"
    }

  init {
    isOpaque = false
    segments.forEach { add(it) }
    strength = Strength.NONE
  }

  companion object {
    // WEAK, FAIR, GOOD, STRONG
    private val LEVELS = Strength.entries.drop(1)
  }
}

// A label with a rounded bar above the text
class Segment(
  strength: Strength,
) : JLabel(strength.label, CENTER) {
  private val litColor = strength.color
  private var lit = false
  private var current = false

  init {
    border = BorderFactory.createEmptyBorder(BAR_HEIGHT + BAR_GAP, 0, 0, 0)
  }

  override fun updateUI() {
    super.updateUI()
    applyState()
  }

  fun setState(lit: Boolean, current: Boolean) {
    this.lit = lit
    this.current = current
    applyState()
    repaint()
  }

  private fun applyState() {
    UIManager.getFont("Label.font")?.also {
      font = it.deriveFont(if (current) Font.BOLD else Font.PLAIN)
    }
    val key = if (current) "Label.foreground" else "Label.disabledForeground"
    foreground = UIManager.getColor(key) ?: Color.GRAY
  }

  override fun paintComponent(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.paint = if (lit) litColor else OFF
    val h = BAR_HEIGHT.toDouble()
    g2.fill(RoundRectangle2D.Double(0.0, 0.0, width.toDouble(), h, h, h))
    g2.dispose()
    super.paintComponent(g)
  }

  companion object {
    private val OFF = Color(0xD0_D0_D0)
    private const val BAR_HEIGHT = 6
    private const val BAR_GAP = 4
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
