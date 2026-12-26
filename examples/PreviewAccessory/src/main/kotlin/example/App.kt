package example

import java.awt.*
import java.awt.image.BufferedImage
import java.beans.PropertyChangeEvent
import java.beans.PropertyChangeListener
import java.io.File
import javax.swing.*
import kotlin.math.roundToInt

fun createUI(): Component {
  val chooser = object : JFileChooser() {
    private var preview: ImagePreview? = null

    override fun updateUI() {
      // Remove the previous listener so that it does not pile up on every LookAndFeel change
      removePropertyChangeListener(preview)
      super.updateUI()
      preview = ImagePreview(this)
      accessory = preview
    }
  }
  val button = JButton("Open JFileChooser")
  button.addActionListener {
    SwingUtilities.updateComponentTreeUI(chooser)
    chooser.showOpenDialog(button.rootPane)
  }
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(GridBagLayout()).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.add(button)
    it.preferredSize = Dimension(320, 240)
  }
}

private class ImagePreview(
  fc: JFileChooser,
) : JComponent(),
  PropertyChangeListener {
  // Keep showing the preview of the selected file after the LookAndFeel is changed
  private var thumbnail = createThumbnail(fc.selectedFile)

  init {
    fc.addPropertyChangeListener(this)
  }

  override fun getPreferredSize() = Dimension(PREVIEW_WIDTH + PREVIEW_MARGIN * 2, 50)

  override fun propertyChange(e: PropertyChangeEvent) {
    when (e.propertyName) {
      JFileChooser.DIRECTORY_CHANGED_PROPERTY -> updateThumbnail(null)
      JFileChooser.SELECTED_FILE_CHANGED_PROPERTY -> updateThumbnail(e.newValue as? File)
    }
  }

  private fun updateThumbnail(file: File?) {
    thumbnail = createThumbnail(file)
    repaint()
  }

  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    thumbnail?.also {
      val x = PREVIEW_MARGIN.coerceAtLeast((width - it.iconWidth) / 2)
      val y = 0.coerceAtLeast((height - it.iconHeight) / 2)
      it.paintIcon(this, g, x, y)
    }
  }

  private fun createThumbnail(file: File?) = file
    ?.let { ImageIcon(it.path) }
    ?.let { if (it.iconWidth > PREVIEW_WIDTH) createScaledIcon(it) else it }

  private fun createScaledIcon(icon: ImageIcon): ImageIcon {
    val scale = PREVIEW_WIDTH / icon.iconWidth.toFloat()
    val newW = PREVIEW_WIDTH
    // The height of a very wide image may be rounded to 0
    val newH = (icon.iconHeight * scale).roundToInt().coerceAtLeast(1)
    val img = BufferedImage(newW, newH, BufferedImage.TYPE_INT_ARGB)
    val g2 = img.createGraphics()
    g2.setRenderingHint(
      RenderingHints.KEY_INTERPOLATION,
      RenderingHints.VALUE_INTERPOLATION_BILINEAR,
    )
    g2.drawImage(icon.image, 0, 0, newW, newH, null)
    g2.dispose()
    return ImageIcon(img)
  }

  companion object {
    private const val PREVIEW_WIDTH = 90
    private const val PREVIEW_MARGIN = 5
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
