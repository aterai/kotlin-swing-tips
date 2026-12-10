package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DragSource
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.IOException
import javax.swing.*

fun createUI() {
  val f1 = JFrame()
  val f2 = JFrame()
  f1.defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
  f2.defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE

  val p1 = DragPanel()
  val p2 = DragPanel()

  p1.border = BorderFactory.createLineBorder(Color.BLACK)
  p2.border = BorderFactory.createLineBorder(Color.BLACK)

  p1.add(JLabel(UIManager.getIcon("OptionPane.warningIcon")))
  p1.add(JLabel(UIManager.getIcon("OptionPane.questionIcon")))
  p1.add(JLabel(UIManager.getIcon("OptionPane.informationIcon")))
  p1.add(JLabel(UIManager.getIcon("OptionPane.errorIcon")))
  p1.add(JLabel("Text"))

  val handler = DragStartHandler()
  p1.addMouseListener(handler)
  p2.addMouseListener(handler)

  val th = LabelTransferHandler()
  p1.transferHandler = th
  p2.transferHandler = th

  val p = JPanel(GridLayout(2, 1))
  p.add(JScrollPane(JTextArea()))
  p.add(p2)

  f1.contentPane.add(p1)
  f2.contentPane.add(p)
  f1.setSize(320, 240)
  f2.setSize(320, 240)
  f1.setLocationRelativeTo(null)

  val pt = f1.location
  pt.translate(340, 0)
  f2.location = pt
  f1.isVisible = true
  f2.isVisible = true
}

private class DragPanel : JPanel() {
  var draggingLabel: JLabel? = null
}

private class DragStartHandler : MouseAdapter() {
  override fun mousePressed(e: MouseEvent) {
    (e.component as? DragPanel)?.also { p ->
      val c = SwingUtilities.getDeepestComponentAt(p, e.x, e.y)
      if (c is JLabel) {
        p.draggingLabel = c
        p.transferHandler.exportAsDrag(p, e, TransferHandler.MOVE)
      }
    }
  }
}

private class LabelTransferHandler : TransferHandler() {
  private val localObjectFlavor = DataFlavor(DragPanel::class.java, "DragPanel")
  private val label = object : JLabel() {
    override fun contains(
      x: Int,
      y: Int,
    ) = false
  }
  private val window = JWindow()

  init {
    window.add(label)
    window.background = Color(0x0, true)
    // MouseMotionListener receives no events during a drag started by a TransferHandler,
    // so track the cursor with a DragSourceMotionListener instead.
    DragSource.getDefaultDragSource().addDragSourceMotionListener {
      window.location = it.location // in screen coordinates
    }
  }

  override fun createTransferable(c: JComponent): Transferable =
    LabelTransferable(localObjectFlavor, c as? DragPanel)

  override fun canImport(support: TransferSupport) =
    support.isDrop && support.isDataFlavorSupported(localObjectFlavor)

  // Called once by exportAsDrag(...) when a drag starts, so the drag window is shown here
  override fun getSourceActions(c: JComponent): Int {
    val l = (c as? DragPanel)?.draggingLabel ?: return NONE
    label.icon = l.icon
    label.text = l.text
    window.pack()
    window.location = l.locationOnScreen
    window.isVisible = true
    return MOVE
  }

  override fun importData(support: TransferSupport): Boolean {
    val src = getDragSourcePanel(support.transferable)
    return src != null && copyDraggingLabel(src, support.component)
  }

  private fun copyDraggingLabel(
    src: DragPanel,
    tgt: Component,
  ): Boolean {
    val l = src.draggingLabel
    val copyable = l != null && tgt is DragPanel
    if (copyable) {
      tgt.add(JLabel(l.text, l.icon, SwingConstants.LEADING))
      tgt.revalidate()
    }
    return copyable
  }

  private fun getDragSourcePanel(transferable: Transferable) = runCatching {
    transferable.getTransferData(localObjectFlavor) as? DragPanel
  }.getOrNull()

  // The data is null if the drag could not be started
  override fun exportDone(
    c: JComponent,
    data: Transferable?,
    action: Int,
  ) {
    val src = c as? DragPanel ?: return
    if (action == MOVE) {
      src.draggingLabel?.also { src.remove(it) }
      src.revalidate()
      src.repaint()
    }
    src.draggingLabel = null
    window.isVisible = false
  }
}

private class LabelTransferable(
  private val localObjectFlavor: DataFlavor,
  private val panel: DragPanel?,
) : Transferable {
  // null if the label has no text
  private val selection = panel?.draggingLabel?.text?.let { StringSelection(it.trim()) }

  override fun getTransferDataFlavors(): Array<DataFlavor> {
    val list = mutableListOf<DataFlavor>()
    if (selection != null) {
      list.addAll(selection.transferDataFlavors)
    }
    list.add(localObjectFlavor)
    return list.toTypedArray()
  }

  override fun isDataFlavorSupported(f: DataFlavor) = transferDataFlavors.contains(f)

  @Throws(UnsupportedFlavorException::class, IOException::class)
  override fun getTransferData(flavor: DataFlavor): Any =
    when {
      localObjectFlavor.equals(flavor) && panel != null -> panel
      selection != null -> selection.getTransferData(flavor)
      else -> throw UnsupportedFlavorException(flavor)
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
    createUI()
  }
}
