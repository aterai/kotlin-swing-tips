package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.event.PopupMenuEvent
import javax.swing.event.PopupMenuListener

fun createUI(): Component {
  val mainMenuBar = createMenuBar()
  val wrappingMenuBar = JMenuBar()
  val p = object : JPanel(BorderLayout()) {
    override fun updateUI() {
      super.updateUI()
      // The JMenuBar that is not currently set on the JRootPane is outside the
      // component tree, so SwingUtilities.updateComponentTreeUI(...) does not reach it.
      // JRootPane#setJMenuBar(...) only calls JMenuBar#updateUI() and does not update
      // its JMenus and their JPopupMenus, so update the detached JMenuBar here.
      // Guard against null in case this is called from the JPanel constructor.
      updateDetachedMenuBarUI(mainMenuBar)
      updateDetachedMenuBarUI(wrappingMenuBar)
    }
  }
  val button = createHamburgerMenuButton(mainMenuBar, p)
  wrappingMenuBar.add(createToolBar(button))
  EventQueue.invokeLater { switchMenuBar(p, wrappingMenuBar) }

  // Keep the JPopupMenu open when its top-level JMenu is pressed again
  val popupKeeper = object : MouseAdapter() {
    override fun mousePressed(e: MouseEvent) {
      (e.component as? JMenu)?.doClick()
    }
  }

  val switchHandler = object : PopupMenuListener {
    override fun popupMenuWillBecomeVisible(e: PopupMenuEvent) {
      // not needed
    }

    override fun popupMenuWillBecomeInvisible(e: PopupMenuEvent) {
      EventQueue.invokeLater {
        if (MenuSelectionManager.defaultManager().selectedPath.isEmpty()) {
          switchMenuBar(p, wrappingMenuBar)
        }
      }
    }

    override fun popupMenuCanceled(e: PopupMenuEvent) {
      EventQueue.invokeLater { p.rootPane.jMenuBar = wrappingMenuBar }
    }
  }
  for (i in 0..<mainMenuBar.menuCount) {
    val menu = mainMenuBar.getMenu(i)
    menu.addMouseListener(popupKeeper)
    menu.popupMenu.addPopupMenuListener(switchHandler)
  }
  p.add(JScrollPane(JTextArea()))
  p.preferredSize = Dimension(320, 240)
  return p
}

private fun updateDetachedMenuBarUI(menuBar: JMenuBar?) {
  if (menuBar != null && menuBar.parent == null) {
    SwingUtilities.updateComponentTreeUI(menuBar)
  }
}

private fun switchMenuBar(c: JComponent, menuBar: JMenuBar) {
  val rootPane = c.rootPane
  rootPane.jMenuBar = menuBar
  // JRootPane#setJMenuBar(...) only replaces the child component,
  // so the layout must be revalidated to resize the new JMenuBar
  rootPane.revalidate()
  rootPane.repaint()
}

private fun createHamburgerMenuButton(menuBar: JMenuBar, p: JComponent): JButton {
  val button = object : JButton("Ξ") {
    override fun getPreferredSize(): Dimension {
      val d = super.getPreferredSize()
      d.height = menuBar.getMenu(0).preferredSize.height
      return d
    }

    override fun updateUI() {
      super.updateUI()
      isContentAreaFilled = false
      isFocusPainted = false
      border = BorderFactory.createEmptyBorder(0, 2, 0, 2)
    }
  }
  button.addActionListener {
    switchMenuBar(p, menuBar)
    EventQueue.invokeLater { menuBar.getMenu(0).doClick() }
  }
  button.setMnemonic('\\')
  button.toolTipText = "Main Menu(Alt+\\)"
  return button
}

private fun createToolBar(button: JButton): JToolBar {
  val toolBar = JToolBar()
  toolBar.isFloatable = false
  toolBar.isOpaque = false
  toolBar.add(button)
  toolBar.add(Box.createHorizontalStrut(5))
  toolBar.add(JLabel("<- Switch to JMenuBar"))
  val checkBox = JCheckBox("JCheckBox")
  checkBox.isOpaque = false
  toolBar.add(checkBox)
  return toolBar
}

private fun createMenuBar(): JMenuBar {
  val menuBar = JMenuBar()
  menuBar.add(createMenu("JMenu1"))
  menuBar.add(createMenu("JMenu2"))
  menuBar.add(createMenu("JMenu3"))
  menuBar.add(createMenu("JMenu4"))
  menuBar.add(createMenu("JMenu5"))
  return menuBar
}

private fun createMenu(title: String): JMenu {
  val menu = JMenu(title)
  menu.add("1")
  menu.add("22")
  menu.add("333")
  menu.addSeparator()
  menu.add("4444")
  menu.add("55555")
  val subMenu = JMenu("sub")
  subMenu.add("666")
  subMenu.add("777")
  menu.add(subMenu)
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
