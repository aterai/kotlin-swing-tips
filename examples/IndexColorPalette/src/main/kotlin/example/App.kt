package example

import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.IndexColorModel
import javax.imageio.ImageIO
import javax.swing.*

private val CELL_SIZE = Dimension(8, 8)

fun createUI(): Component {
  val url = Thread.currentThread().contextClassLoader.getResource("example/duke.gif")
  val image = url?.openStream()?.use(ImageIO::read) ?: createMissingImage()

  val filledImage: Image
  val box = JPanel(GridBagLayout())
  val colorModel = image.colorModel
  if (colorModel is IndexColorModel) {
    filledImage = fillTransparentPixels(image, colorModel, Color.RED)
    box.add(JScrollPane(createIndexedColorList(colorModel)))
  } else {
    filledImage = image
    box.add(JLabel("No IndexColorModel"))
  }

  val p = JPanel()
  p.add(JLabel(ImageIcon(image)))
  p.add(JLabel(ImageIcon(filledImage)))

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(box)
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createIndexedColorList(
  model: IndexColorModel,
) = object : JList<IndexedColor>(PaletteListModel(model)) {
  override fun updateUI() {
    cellRenderer = null
    super.updateUI()
    layoutOrientation = HORIZONTAL_WRAP
    visibleRowCount = 8
    fixedCellWidth = CELL_SIZE.width
    fixedCellHeight = CELL_SIZE.height
    selectionModel.selectionMode = ListSelectionModel.SINGLE_INTERVAL_SELECTION
    border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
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
          (it as? JLabel)?.also { label ->
            label.icon = ColorIcon(value.color)
            label.toolTipText = "index: ${value.index}"
            val bc = if (value.isTransparent) Color.RED else Color.WHITE
            label.border = BorderFactory.createLineBorder(bc)
          }
        }
    }
  }
}

private fun fillTransparentPixels(
  image: BufferedImage,
  model: IndexColorModel,
  color: Color,
): Image {
  val size = model.mapSize
  val palette = IntArray(size)
  model.getRGBs(palette)
  val transparentIndex = model.transparentPixel
  if (transparentIndex >= 0) {
    palette[transparentIndex] = color.rgb
  }
  // Only the palette is replaced, the pixels (color indices) are shared with the original image
  val filledModel = IndexColorModel(
    model.pixelSize,
    size,
    palette,
    0,
    true,
    -1,
    model.transferType,
  )
  return BufferedImage(filledModel, image.raster, false, null)
}

private fun createMissingImage(): BufferedImage {
  val missingIcon = UIManager.getIcon("OptionPane.errorIcon")
  val w = missingIcon.iconWidth
  val h = missingIcon.iconHeight
  val bi = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
  val g2 = bi.createGraphics()
  missingIcon.paintIcon(null, g2, 0, 0)
  g2.dispose()
  return bi
}

private data class IndexedColor(
  val index: Int,
  val color: Color,
  val isTransparent: Boolean,
)

private class PaletteListModel(
  private val model: IndexColorModel,
) : AbstractListModel<IndexedColor>() {
  override fun getSize() = model.mapSize

  override fun getElementAt(i: Int): IndexedColor {
    val isTransparent = i == model.transparentPixel
    return IndexedColor(i, Color(model.getRGB(i)), isTransparent)
  }
}

private class ColorIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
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
