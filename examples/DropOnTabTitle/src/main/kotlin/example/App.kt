package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DnDConstants
import java.awt.dnd.DragGestureEvent
import java.awt.dnd.DragGestureListener
import java.awt.dnd.DragSource
import java.awt.dnd.DragSourceAdapter
import java.awt.dnd.DragSourceDragEvent
import java.awt.dnd.DragSourceEvent
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetContext
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import javax.swing.*

fun createUI(): Component {
  val tabs = JTabbedPane()
  tabs.addTab("Tab:000", JScrollPane(DnDList(createModel(0))))
  tabs.addTab("Tab:001", JScrollPane(DnDList(createModel(1))))
  tabs.addTab("Tab:002", JScrollPane(DnDList(createModel(2))))
  DropTarget(tabs, DnDConstants.ACTION_MOVE, TabTitleDropTargetListener(), true)

  return JPanel(BorderLayout()).also {
    it.add(tabs)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel(index: Int) = DefaultListModel<String>().also {
  it.addElement("$index - 1111")
  it.addElement("$index - 22222222")
  it.addElement("$index - 333333333333")
  it.addElement("$index - 444444444444444444")
  it.addElement("$index - 5555555555")
  it.addElement("$index - ****")
}

private class DnDList<E>(
  model: ListModel<E>,
) : JList<E>(model),
  DragGestureListener,
  Transferable {
  init {
    DragSource.getDefaultDragSource().createDefaultDragGestureRecognizer(
      this,
      DnDConstants.ACTION_MOVE,
      this,
    )
  }

  // Interface: DragGestureListener
  override fun dragGestureRecognized(e: DragGestureEvent) {
    if (isSelectionEmpty) {
      return // there is nothing to move
    }
    runCatching {
      e.startDrag(DragSource.DefaultMoveDrop, this, ListDragSourceListener())
    }
  }

  // Interface: Transferable
  @Throws(UnsupportedFlavorException::class)
  override fun getTransferData(flavor: DataFlavor): Any {
    if (!isDataFlavorSupported(flavor)) {
      throw UnsupportedFlavorException(flavor)
    }
    return this
  }

  override fun getTransferDataFlavors() = arrayOf(FLAVOR)

  override fun isDataFlavorSupported(flavor: DataFlavor) = FLAVOR == flavor

  companion object {
    val FLAVOR = DataFlavor(DataFlavor.javaJVMLocalObjectMimeType, "DnDList")
  }
}

private class TabTitleDropTargetListener : DropTargetAdapter() {
  override fun dragOver(e: DropTargetDragEvent) {
    // Reject data dragged from outside, such as files or text from other applications
    val supported = e.isDataFlavorSupported(DnDList.FLAVOR)
    if (supported && getDropTabIndex(e.dropTargetContext, e.location) >= 0) {
      e.acceptDrag(e.dropAction)
    } else {
      e.rejectDrag()
    }
  }

  override fun drop(e: DropTargetDropEvent) {
    val context = e.dropTargetContext
    val index = getDropTabIndex(context, e.location)
    val tabbedPane = context.component as? JTabbedPane
    val supported = e.isDataFlavorSupported(DnDList.FLAVOR)
    if (tabbedPane != null && index >= 0 && supported) {
      e.acceptDrop(e.dropAction)
      val tabComponent = tabbedPane.getComponentAt(index)
      e.dropComplete(moveSelectedItems(e.transferable, tabComponent))
    } else {
      e.rejectDrop()
    }
  }

  @Suppress("UNCHECKED_CAST")
  private fun moveSelectedItems(
    transferable: Transferable,
    tabComponent: Component,
  ) = runCatching {
    val sourceList = transferable.getTransferData(DnDList.FLAVOR) as? JList<String>
    val viewport = (tabComponent as? JScrollPane)?.viewport
    val targetList = SwingUtilities.getUnwrappedView(viewport) as? JList<String>
    val sourceModel = sourceList?.model as? DefaultListModel<String>
    val targetModel = targetList?.model as? DefaultListModel<String>
    val movable = sourceModel != null && targetModel != null
    if (movable) {
      // Remove from the end so that the remaining indices stay valid, and always
      // insert at the same position so that the original order is preserved
      val insertIndex = targetModel.size()
      sourceList.selectedIndices.reversed().forEach {
        targetModel.add(insertIndex, sourceModel.remove(it))
      }
    }
    movable
  }.getOrDefault(false)

  // Returns the index of the tab at the point,
  // or -1 if there is no tab or it is the selected tab
  private fun getDropTabIndex(
    context: DropTargetContext,
    pt: Point,
  ): Int {
    val tabbedPane = context.component as? JTabbedPane ?: return -1
    val index = tabbedPane.indexAtLocation(pt.x, pt.y)
    return if (index == tabbedPane.selectedIndex) -1 else index
  }
}

private class ListDragSourceListener : DragSourceAdapter() {
  override fun dragEnter(e: DragSourceDragEvent) {
    e.dragSourceContext.cursor = DragSource.DefaultMoveDrop
  }

  override fun dragExit(e: DragSourceEvent) {
    e.dragSourceContext.cursor = DragSource.DefaultMoveNoDrop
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
