package example

import java.awt.*
import java.awt.event.HierarchyEvent
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import javax.swing.*
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableRowSorter

private const val PROGRESS_COLUMN = 2
private const val WORKER_COLUMN = 3

private val columnNames = arrayOf("No.", "Name", "Progress", "")
private val model = DefaultTableModel(columnNames, 0)
private val table = object : JTable(model) {
  override fun updateUI() {
    super.updateUI()
    val progressIndex = convertColumnIndexToView(PROGRESS_COLUMN)
    val progressColumn = getColumnModel().getColumn(progressIndex)
    progressColumn.setCellRenderer(ProgressRenderer())
  }

  override fun isCellEditable(row: Int, column: Int) = false
}
private var rowNumber = 0
private val executor = Executors.newSingleThreadExecutor()

fun createUI(): Component {
  table.rowSorter = TableRowSorter(model)
  // Hide the last column only once here, not in JTable#updateUI(), because the
  // column no longer exists in the TableColumnModel when the LookAndFeel is
  // changed. Its value (a SwingWorker) is still available from the TableModel.
  table.removeColumn(table.columnModel.getColumn(WORKER_COLUMN))
  addProgressRow("Name 1", "Done(0ms)", null)

  val scrollPane = JScrollPane(table)
  scrollPane.viewport.background = Color.WHITE
  table.componentPopupMenu = TablePopupMenu()
  table.fillsViewportHeight = true
  table.intercellSpacing = Dimension()
  table.setShowGrid(false)
  table.putClientProperty("terminateEditOnFocusLost", true)

  table.columnModel.getColumn(0).also {
    it.maxWidth = 60
    it.minWidth = 60
    it.resizable = false
  }

  val button = JButton("add")
  button.addActionListener { addActionPerformed() }

  return JPanel(BorderLayout()).also {
    it.addHierarchyListener { e ->
      val cf = e.changeFlags.toInt() and HierarchyEvent.DISPLAYABILITY_CHANGED
      if (cf != 0 && !e.component.isDisplayable) {
        executor.shutdownNow()
      }
    }
    it.add(button, BorderLayout.SOUTH)
    it.add(scrollPane)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun addProgressRow(name: String, progress: Any, worker: SwingWorker<*, *>?) {
  val rowData = arrayOf(rowNumber, name, progress, worker)
  model.addRow(rowData)
  rowNumber++
}

private fun addActionPerformed() {
  val worker = ProgressWorker()
  addProgressRow("example", 0, worker)
  executor.execute(worker)
}

private fun rowIndexOf(worker: SwingWorker<*, *>?) = (0..<model.rowCount)
  .firstOrNull { model.getValueAt(it, WORKER_COLUMN) == worker }
  ?: -1

private fun setProgressValue(worker: SwingWorker<*, *>, value: Any) {
  val modelRow = rowIndexOf(worker)
  if (modelRow >= 0) {
    model.setValueAt(value, modelRow, PROGRESS_COLUMN)
  }
}

private class ProgressWorker : BackgroundTask() {
  override fun process(chunks: MutableList<Int>) {
    if (table.isDisplayable && !isCancelled) {
      // Only the latest value is displayed, so the older ones can be skipped.
      setProgressValue(this, chunks.last())
    } else {
      cancel(true)
    }
  }

  override fun done() {
    val text = if (isCancelled) "Cancelled" else this.resultMessage
    setProgressValue(this, text)
  }
}

private class ProgressRenderer : TableCellRenderer {
  private val progressBar = JProgressBar()
  private val renderer = DefaultTableCellRenderer()

  init {
    progressBar.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2))
  }

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component? = if (value is Int) {
    // The task is not done yet: use the JProgressBar as the renderer.
    progressBar.setValue(value)
    progressBar
  } else {
    // The progress value has been replaced with a message.
    renderer.getTableCellRendererComponent(
      table,
      value,
      isSelected,
      hasFocus,
      row,
      column,
    )
  }
}

private class TablePopupMenu : JPopupMenu() {
  private val cancelMenuItem: JMenuItem
  private val deleteMenuItem: JMenuItem

  init {
    add("add").addActionListener { addActionPerformed() }
    addSeparator()
    cancelMenuItem = add("cancel")
    cancelMenuItem.addActionListener { cancelActionPerformed() }
    deleteMenuItem = add("delete")
    deleteMenuItem.addActionListener { deleteActionPerformed() }
  }

  override fun show(c: Component?, x: Int, y: Int) {
    if (c is JTable) {
      val hasSelection = c.selectedRowCount > 0
      cancelMenuItem.setEnabled(hasSelection)
      deleteMenuItem.setEnabled(hasSelection)
      super.show(c, x, y)
    }
  }

  fun cancelWorker(modelRow: Int) {
    val worker = model.getValueAt(modelRow, WORKER_COLUMN) as? SwingWorker<*, *>
    if (worker != null && !worker.isDone) {
      worker.cancel(true)
      // Newer JDKs do not call SwingWorker#done() if the task is
      // cancelled while it is still waiting in the queue of the executor.
      model.setValueAt("Cancelled", modelRow, PROGRESS_COLUMN)
    }
  }

  fun deleteActionPerformed() {
    val modelRows = table.selectedRows
      .map { viewRowIndex -> table.convertRowIndexToModel(viewRowIndex) }
      .sorted()
    for (i in modelRows.indices.reversed()) {
      cancelWorker(modelRows[i])
      model.removeRow(modelRows[i])
    }
    table.clearSelection()
  }

  fun cancelActionPerformed() {
    val selection = table.selectedRows
    for (viewRow in selection) {
      cancelWorker(table.convertRowIndexToModel(viewRow))
    }
  }
}

private open class BackgroundTask : SwingWorker<Int, Int>() {
  private val randomSleep = (1..50).random()
  protected val resultMessage: String
    get() {
      val text = try {
        "Done(${get()}ms)"
      } catch (ex: InterruptedException) {
        Thread.currentThread().interrupt()
        ex.message
      } catch (ex: ExecutionException) {
        ex.message
      }
      return text ?: "Interrupted"
    }

  @Throws(InterruptedException::class)
  override fun doInBackground(): Int {
    val lengthOfTask = 120
    var current = 0
    var total = 0
    while (current <= lengthOfTask && !isCancelled) {
      publish(100 * current / lengthOfTask)
      total += sleepRandomly()
      current++
    }
    return total
  }

  @Throws(InterruptedException::class)
  private fun sleepRandomly(): Int {
    val sleepTime = randomSleep
    Thread.sleep(sleepTime.toLong())
    return sleepTime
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
