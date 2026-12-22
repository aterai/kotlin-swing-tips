package example

import java.awt.*
import java.awt.image.BufferedImage
import javax.swing.*
import javax.swing.text.Element
import javax.swing.text.html.HTMLEditorKit
import javax.swing.text.html.ImageView
import kotlin.math.roundToInt

private const val TEXT = "********************"
private const val LINE = "<span style='background-color:red'>$TEXT</span><br/>\n"
private const val THUMBNAIL_SCALE = .02f
private val label = JLabel("screenshot")

fun createUI(): Component {
  label.verticalAlignment = SwingConstants.CENTER
  label.verticalTextPosition = SwingConstants.BOTTOM
  label.horizontalAlignment = SwingConstants.CENTER
  label.horizontalTextPosition = SwingConstants.CENTER

  val cl = Thread.currentThread().contextClassLoader
  val path = cl.getResource("example/GIANT_TCR1_2013.jpg")
  val header = LINE.repeat(50)
  val footer = LINE.repeat(3)
  val html = header + "<p><img src='$path'></p>" + footer
  // The actual size of the GIANT_TCR1_2013.jpg image
  val w = 2048
  val h = 1360
  val sizedImg = "<p><img src='$path' width='$w' height='$h'></p>"
  val sizedHtml = header + sizedImg + footer

  // [JDK-8223384] ImageView incorrectly calculates size when synchronously loaded - Java Bug System
  // https://bugs.openjdk.org/browse/JDK-8223384
  val editors = listOf(
    createEditorPane(HTMLEditorKit()),
    createEditorPane(HTMLEditorKit()),
    createEditorPane(ImageLoadSynchronouslyHtmlEditorKit()),
  )
  val texts = listOf(html, sizedHtml, html)
  editors[0].text = texts[0]

  val tabs = JTabbedPane()
  tabs.addTab("default", JScrollPane(editors[0]))
  tabs.addTab("<img width='%d' ...", JScrollPane(editors[1]))
  tabs.addTab("LoadsSynchronously", JScrollPane(editors[2]))
  tabs.addChangeListener {
    val i = tabs.selectedIndex
    if (i >= 0) {
      val editor = editors[i]
      // Reload the HTML every time so that the images are loaded again
      editor.text = texts[i]
      // Take the screenshot after the editor has been laid out with the new text
      EventQueue.invokeLater { label.icon = createThumbnail(editor) }
    }
  }

  return JPanel(BorderLayout()).also {
    it.add(tabs)
    it.add(label, BorderLayout.EAST)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createEditorPane(kit: HTMLEditorKit) = JEditorPane().also {
  it.editorKit = kit
}

private fun createThumbnail(c: JComponent): Icon {
  // Avoid IllegalArgumentException from BufferedImage when the scaled size is 0
  val w = (c.width * THUMBNAIL_SCALE).roundToInt().coerceAtLeast(1)
  val h = (c.height * THUMBNAIL_SCALE).roundToInt().coerceAtLeast(1)
  val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
  val g2 = image.createGraphics()
  g2.scale(THUMBNAIL_SCALE.toDouble(), THUMBNAIL_SCALE.toDouble())
  c.print(g2)
  g2.dispose()
  return ImageIcon(image)
}

private class ImageLoadSynchronouslyHtmlEditorKit : HTMLEditorKit() {
  override fun getViewFactory() = object : HTMLFactory() {
    override fun create(elem: Element) = super.create(elem).also {
      if (it is ImageView) {
        it.loadsSynchronously = true
      }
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
