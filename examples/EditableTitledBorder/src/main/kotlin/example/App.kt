package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseListener
import javax.swing.*
import javax.swing.border.AbstractBorder
import javax.swing.border.Border
import javax.swing.border.TitledBorder

private val HELP = """
  Start editing: Double-Click
  Commit rename: field-focusLost, Enter-Key
  Cancel editing: Esc-Key, title.isEmpty
""".trimIndent()

fun createUI(): Component {
  val l1 = object : JScrollPane(JTree()) {
    override fun updateUI() {
      val oldBorder = border as? EditableTitledBorder
      val title = oldBorder?.title ?: "JTree 111111111111111"
      oldBorder?.uninstall()
      border = null
      super.updateUI()
      border = EditableTitledBorder(title, this)
    }
  }

  val l2 = object : JScrollPane(JTextArea(HELP)) {
    override fun updateUI() {
      val oldBorder = border as? EditableTitledBorder
      val title = oldBorder?.title ?: "JTextArea"
      oldBorder?.uninstall()
      border = null
      super.updateUI()
      border = EditableTitledBorder(
        null,
        title,
        TitledBorder.RIGHT,
        TitledBorder.BOTTOM,
        this,
      )
    }
  }

  return JPanel(GridLayout(0, 1, 5, 5)).also {
    it.add(l1)
    it.add(l2)
    it.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
    it.preferredSize = Dimension(320, 240)
  }
}

private class EditableTitledBorder(
  border: Border?,
  title: String,
  justification: Int,
  pos: Int,
  font: Font?,
  private val comp: Component,
) : TitledBorder(border, title, justification, pos, font) {
  private val editor = JTextField()
  private val renderer = JLabel()
  private val titleClickHandler = object : MouseAdapter() {
    override fun mouseClicked(e: MouseEvent) {
      val isDoubleClick = e.clickCount >= 2
      if (isDoubleClick && getTitleBounds(e.component).contains(e.point)) {
        startEditing()
      }
    }
  }
  private val cancelEditing = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      glassPane.isVisible = false
    }
  }
  private val renameTitle = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      val str = editor.text.trim()
      if (str.isNotEmpty()) {
        setTitle(str)
      }
      glassPane.isVisible = false
    }
  }

  // JLabel is used because the JComponent constructor does not call updateUI()
  private val glassPane: Container = object : JLabel() {
    private var listener: MouseListener? = null
    private var resizeHandler: ComponentAdapter? = null

    override fun updateUI() {
      removeMouseListener(listener)
      removeComponentListener(resizeHandler)
      super.updateUI()
      focusTraversalPolicy = object : DefaultFocusTraversalPolicy() {
        override fun accept(c: Component) = c == editor
      }
      listener = object : MouseAdapter() {
        override fun mouseClicked(e: MouseEvent) {
          if (!editor.bounds.contains(e.point)) {
            val id = ActionEvent.ACTION_PERFORMED
            renameTitle.actionPerformed(ActionEvent(e.component, id, ""))
          }
        }
      }
      addMouseListener(listener)
      resizeHandler = object : ComponentAdapter() {
        override fun componentResized(e: ComponentEvent?) {
          setVisible(false)
        }
      }
      addComponentListener(resizeHandler)
      isOpaque = false
    }

    override fun setVisible(flag: Boolean) {
      super.setVisible(flag)
      isFocusTraversalPolicyProvider = flag
      isFocusCycleRoot = flag
    }
  }

  init {
    comp.addMouseListener(titleClickHandler)
    glassPane.add(editor)
    val im = editor.getInputMap(JComponent.WHEN_FOCUSED)
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "rename-title")
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel-editing")
    val am = editor.actionMap
    am.put("rename-title", renameTitle)
    am.put("cancel-editing", cancelEditing)
  }

  constructor(
    title: String,
    c: Component,
  ) : this(null, title, LEADING, DEFAULT_POSITION, null, c)

  constructor(
    border: Border?,
    title: String,
    justification: Int,
    pos: Int,
    c: Component,
  ) : this(border, title, justification, pos, null, c)

  // Call this before replacing the border so that the component does not keep the old listener
  fun uninstall() {
    comp.removeMouseListener(titleClickHandler)
    glassPane.isVisible = false
  }

  private fun startEditing() {
    SwingUtilities.getRootPane(comp)?.also { showEditor(it) }
  }

  private fun showEditor(rootPane: JRootPane) {
    rootPane.glassPane = glassPane
    rootPane.validate()
    val r = SwingUtilities.convertRectangle(comp, getTitleBounds(comp), glassPane)
    r.grow(2, 2)
    editor.bounds = r
    editor.text = getTitle()
    // A newly installed glass pane is resized by the validate() call above, and its
    // componentResized event hides it, so show the editor after that event is dispatched
    EventQueue.invokeLater {
      glassPane.isVisible = true
      editor.selectAll()
      editor.requestFocusInWindow()
    }
  }

  override fun isBorderOpaque() = true

  private fun resolvePosition(): Int {
    val position = getTitlePosition()
    return if (position == DEFAULT_POSITION) TOP else position
  }

  private fun resolveJustification(c: Component): Int {
    val leftToRight = c.componentOrientation.isLeftToRight
    return when (val justification = getTitleJustification()) {
      DEFAULT_JUSTIFICATION -> if (leftToRight) LEFT else RIGHT
      LEADING -> if (leftToRight) LEFT else RIGHT
      TRAILING -> if (leftToRight) RIGHT else LEFT
      else -> justification
    }
  }

  private fun getTitleBounds(c: Component): Rectangle {
    val border = getBorder()
    val edge = if (border is TitledBorder) 0 else EDGE_SPACING
    val i = getBorderInsets(border, c)
    val label = renderer.also {
      it.text = getTitle()
      it.font = getFont(c)
      it.componentOrientation = c.componentOrientation
      it.isEnabled = c.isEnabled
    }
    val size = label.preferredSize
    val r = Rectangle(c.width - i.left - i.right, size.height)
    calcLabelPosition(c, edge, i, r)
    calcLabelJustification(c, size, i, r)
    return r
  }

  private fun calcLabelPosition(
    c: Component,
    edge: Int,
    insets: Insets,
    labelRect: Rectangle,
  ) {
    when (resolvePosition()) {
      ABOVE_TOP -> {
        insets.left = 0
        insets.right = 0
      }

      TOP -> {
        insets.top = edge + insets.top / 2 - labelRect.height / 2
        if (insets.top >= edge) {
          labelRect.y += insets.top
        }
      }

      BELOW_TOP -> {
        val v = insets.top + edge
        labelRect.y += v
      }

      ABOVE_BOTTOM -> {
        val v = insets.bottom + edge
        labelRect.y += c.height - labelRect.height - v
      }

      BOTTOM -> {
        labelRect.y += c.height - labelRect.height
        insets.bottom = edge + (insets.bottom - labelRect.height) / 2
        if (insets.bottom >= edge) {
          labelRect.y -= insets.bottom
        }
      }

      BELOW_BOTTOM -> {
        insets.left = 0
        insets.right = 0
        labelRect.y += c.height - labelRect.height
      }
    }
    insets.left += edge + TEXT_INSET_H
    insets.right += edge + TEXT_INSET_H
  }

  private fun calcLabelJustification(
    c: Component,
    size: Dimension,
    insets: Insets,
    labelRect: Rectangle,
  ) {
    if (labelRect.width > size.width) {
      labelRect.width = size.width
    }
    when (resolveJustification(c)) {
      LEFT -> labelRect.x += insets.left
      RIGHT -> labelRect.x += c.width - insets.right - labelRect.width
      CENTER -> labelRect.x += (c.width - labelRect.width) / 2
    }
  }

  private fun getBorderInsets(
    border: Border?,
    c: Component,
  ): Insets {
    val ins = Insets(0, 0, 0, 0)
    return when (border) {
      null -> ins
      is AbstractBorder -> border.getBorderInsets(c, ins)
      else -> border.getBorderInsets(c)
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
