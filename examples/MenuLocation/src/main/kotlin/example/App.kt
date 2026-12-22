package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*

fun createUI(): Component {
  UIManager.put("Menu.submenuPopupOffsetX", -16)
  UIManager.put("Menu.submenuPopupOffsetY", -3)
  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = createMenuBar() }
    it.add(JScrollPane(JTextArea()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createMenuBar() = JMenuBar().also {
  it.add(createMenu("File"))
  it.add(Box.createHorizontalGlue())
  it.add(createMenu("☰")) // \u2630
}

private fun createMenu(title: String): JMenu {
  val menu = object : JMenu(title) {
    override fun setPopupMenuVisible(b: Boolean) {
      if (b && isTopLevelMenu) {
        val p = location
        val r = rootPane.bounds
        val popupSize = popupMenu.preferredSize
        val menuSize = size
        // The custom menu location cannot be cleared once it is set,
        // so it must also be reset to the default position (left-aligned)
        // when the JPopupMenu fits within the parent window.
        val overflow = p.x + popupSize.width > r.width
        val x = if (overflow) menuSize.width - popupSize.width else 0
        setMenuLocation(x, menuSize.height)
      }
      super.setPopupMenuVisible(b)
    }
  }
  menu.add(Box.createHorizontalStrut(200))
  val bookmarks = createTitledMenu("Bookmarks")
  bookmarks.add("Item 1")
  bookmarks.add("Item 2")
  bookmarks.add(Box.createHorizontalStrut(200))
  menu.add(bookmarks)
  val offsetMenu = JMenu("submenuPopupOffsetX")
  offsetMenu.add("Item 3")
  offsetMenu.add("Item 4")
  menu.add(offsetMenu)
  menu.add("Item 5")
  menu.add("Item 6")
  val help = createTitledMenu("Help")
  help.add("Help 1")
  help.add("Help 2")
  help.add("Help 3")
  help.add("Help 4")
  menu.add(help)
  return menu
}

private fun createTitledMenu(title: String): JMenu {
  val menu = object : JMenu(title) {
    override fun setPopupMenuVisible(b: Boolean) {
      popupMenu.setPopupSize(parent.preferredSize)
      val p = location
      setMenuLocation(-p.x, -p.y)
      super.setPopupMenuVisible(b)
    }

    override fun add(item: JMenuItem): JMenuItem {
      item.maximumSize = Dimension(Short.MAX_VALUE.toInt(), item.preferredSize.height)
      return super.add(item)
    }
  }
  // The JPopupMenu of this menu is displayed exactly over the parent JPopupMenu.
  // A lightweight JPopupMenu skips the overlap check when repainting
  // (JPopupMenu#alwaysOnTop()), so the highlight of this JMenu in the parent
  // JPopupMenu may be painted over this popup. Use a heavyweight popup instead.
  menu.popupMenu.isLightWeightPopupEnabled = false
  menu.delay = 100_000
  menu.addMouseListener(object : MouseAdapter() {
    override fun mousePressed(e: MouseEvent) {
      (e.component as? AbstractButton)?.doClick()
      menu.popupMenu.isVisible = true
    }
  })
  val button = JButton(" < ").also {
    it.border = BorderFactory.createLineBorder(Color.LIGHT_GRAY)
    it.isContentAreaFilled = false
    it.isFocusPainted = false
    it.background = Color.WHITE
    it.isOpaque = false
    it.addMouseMotionListener(object : MouseAdapter() {
      override fun mouseMoved(e: MouseEvent) {
        e.component.parent.repaint()
      }
    })
    it.addActionListener { menu.popupMenu.isVisible = false }
  }
  val titleBar = JMenuItem().also {
    it.isOpaque = true
    it.isEnabled = false
    it.isFocusable = false
    it.layout = BorderLayout(0, 0)
    it.add(button, BorderLayout.WEST)
    it.add(JLabel(title, SwingConstants.CENTER))
    it.add(Box.createHorizontalStrut(button.preferredSize.width), BorderLayout.EAST)
    it.preferredSize = Dimension(200, 24)
  }
  menu.add(titleBar)
  return menu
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
