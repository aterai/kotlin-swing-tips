package example

import java.awt.*
import javax.swing.*
import javax.swing.text.AbstractDocument
import javax.swing.text.AttributeSet
import javax.swing.text.Element
import javax.swing.text.ParagraphView
import javax.swing.text.SimpleAttributeSet
import javax.swing.text.StyleConstants
import javax.swing.text.StyledEditorKit
import javax.swing.text.ViewFactory

fun createUI(): Component {
  val charAttr = SimpleAttributeSet()
  StyleConstants.setForeground(charAttr, Color.RED)
  StyleConstants.setFontSize(charAttr, 32)

  // The line spacing is a factor of the row height, so larger fonts get wider gaps
  val paragraphAttr = SimpleAttributeSet()
  StyleConstants.setLineSpacing(paragraphAttr, .5f)

  val editor1 = JTextPane()
  // Paragraphs inserted later inherit the attributes of the initial empty paragraph
  editor1.setParagraphAttributes(paragraphAttr, false)
  setSampleText(editor1, charAttr)

  val editor2 = JTextPane()
  editor2.editorKit = BottomInsetEditorKit()
  setSampleText(editor2, charAttr)
  val sp = JSplitPane(JSplitPane.VERTICAL_SPLIT)
  sp.topComponent = JScrollPane(editor1)
  sp.bottomComponent = JScrollPane(editor2)
  sp.resizeWeight = .5

  return JPanel(BorderLayout()).also {
    it.add(sp)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun setSampleText(
  textPane: JTextPane,
  attr: AttributeSet,
) {
  textPane.text = "12341234\n1234 567890 5555 66666 77777\n88 999999 "
  runCatching {
    val doc = textPane.styledDocument
    doc.insertString(doc.length, "134500698\n", attr)
  }
}

private class BottomInsetEditorKit : StyledEditorKit() {
  override fun getViewFactory(): ViewFactory {
    val defaultFactory = super.getViewFactory()
    return ViewFactory { elem ->
      if (AbstractDocument.ParagraphElementName == elem.name) {
        BottomInsetParagraphView(elem)
      } else {
        defaultFactory.create(elem)
      }
    }
  }
}

private class BottomInsetParagraphView(
  element: Element,
) : ParagraphView(element) {
  // This inset is added once per paragraph, not between its wrapped rows
  override fun getBottomInset(): Short = 5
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
