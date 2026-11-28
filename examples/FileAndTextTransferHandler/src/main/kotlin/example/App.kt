package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import javax.swing.*
import javax.swing.text.BadLocationException
import javax.swing.text.DefaultEditorKit
import javax.swing.text.Document
import javax.swing.text.JTextComponent
import javax.swing.text.PlainDocument

private val tabbedPane = JTabbedPane()

private fun createUI(): Component {
  EventQueue.invokeLater {
    val root = tabbedPane.rootPane
    root.transferHandler = FileTransferHandler()
    val layer = root.layeredPane
    layer.transferHandler = FileTransferHandler()
    val container = root.contentPane
    if (container is JComponent) {
      container.transferHandler = FileTransferHandler()
    }
    val window = SwingUtilities.getWindowAncestor(tabbedPane)
    if (window is JFrame) {
      window.transferHandler = FileTransferHandler()
    }
  }

  val textArea = JTextArea()
  textArea.dragEnabled = true

  tabbedPane.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
  tabbedPane.addTab("Default", JScrollPane(textArea))
  addTab("*untitled*", PlainDocument())

  val button = JButton("open")
  button.addActionListener {
    val chooser = JFileChooser()
    val ret = chooser.showOpenDialog(tabbedPane.rootPane)
    if (ret == JFileChooser.APPROVE_OPTION) {
      addFileTabs(listOf(chooser.selectedFile))
    }
  }

  val field = JTextField(16)
  field.text = "setDragEnabled(true)"
  field.dragEnabled = true

  val p = JPanel()
  p.add(field)
  p.add(button)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(tabbedPane)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun addTab(
  title: String,
  doc: Document,
) {
  val textArea = JTextArea(doc)
  textArea.dragEnabled = true
  DropTarget(textArea, DnDConstants.ACTION_COPY, FileDropTargetListener(), true)
  tabbedPane.addTab(title, JScrollPane(textArea))
  tabbedPane.selectedIndex = tabbedPane.tabCount - 1
}

private fun addFileTabs(list: List<*>): Boolean {
  FileTabLoader(list).execute()
  return list.isNotEmpty()
}

private fun getFileList(transferable: Transferable) = runCatching {
  transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
}.getOrNull().orEmpty()

private class FileTabLoader(
  private val list: List<*>,
) : SwingWorker<Unit, Pair<String, Document>>() {
  // Written in doInBackground() and read in done(),
  // which is guaranteed to run after doInBackground() has completed.
  private var failed = false

  override fun doInBackground() {
    // Read the files off the EDT into documents that are not displayed yet,
    // and add the tabs on the EDT in process(...)
    for (file in list.filterIsInstance<File>()) {
      try {
        publish(file.name to readDocument(file))
      } catch (_: IOException) {
        failed = true
      } catch (_: BadLocationException) {
        failed = true
      }
    }
  }

  override fun process(chunks: List<Pair<String, Document>>) {
    for ((title, doc) in chunks) {
      addTab(title, doc)
    }
  }

  override fun done() {
    if (failed) {
      UIManager.getLookAndFeel().provideErrorFeedback(tabbedPane)
    }
  }

  @Throws(IOException::class, BadLocationException::class)
  private fun readDocument(file: File): Document {
    val doc = PlainDocument()
    Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8).use {
      // Same as JTextArea#read(...): DefaultEditorKit normalizes the line separators
      DefaultEditorKit().read(it, doc, 0)
    }
    return doc
  }
}

private class FileDropTargetListener : DropTargetAdapter() {
  override fun drop(e: DropTargetDropEvent) {
    val transferable = e.transferable
    // The source of a DropTargetDropEvent is the DropTargetContext, not the DropTarget
    val c = e.dropTargetContext.component
    if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
      e.acceptDrop(DnDConstants.ACTION_COPY)
      e.dropComplete(addFileTabs(getFileList(transferable)))
    } else if (c is JTextComponent) {
      // The drop must be accepted before the dropped data can be transferred
      e.acceptDrop(DnDConstants.ACTION_COPY)
      e.dropComplete(importText(c, transferable))
    } else {
      e.rejectDrop()
    }
  }

  private fun importText(
    textComponent: JTextComponent,
    transferable: Transferable,
  ) = textComponent.transferHandler?.importData(textComponent, transferable) == true
}

private class FileTransferHandler : TransferHandler() {
  override fun canImport(support: TransferSupport): Boolean {
    val supported = support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
    return support.isDrop && supported
  }

  override fun importData(support: TransferSupport): Boolean {
    val list = getFileList(support.transferable)
    return addFileTabs(list)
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
