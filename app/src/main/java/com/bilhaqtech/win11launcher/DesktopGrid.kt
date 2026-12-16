package com.bilhaqtech.win11launcher

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** A place on the desktop icon grid; columns run left to right, rows top to bottom. */
data class GridCell(val col: Int, val row: Int)

/**
 * The desktop icon grid, as on Windows: icons sit in cells, fill each column top to bottom, and can
 * be dragged to any free cell. With auto arrange on, dragging changes their order instead.
 */
object DesktopGrid {
    /** Room for the icon and two lines of its name. */
    fun cellSize(iconSize: IconSize): DpSize =
        DpSize(iconSize.dp + 34.dp, iconSize.dp + 24.dp + (iconSize.fontSize * 2.9f).dp)

    fun rows(areaHeight: Dp, cell: DpSize): Int = (areaHeight / cell.height).toInt().coerceAtLeast(1)
    fun cols(areaWidth: Dp, cell: DpSize): Int = (areaWidth / cell.width).toInt().coerceAtLeast(1)

    /** The cell in column-major order: the [index]-th icon when they fill columns top to bottom. */
    fun cellOf(index: Int, rows: Int) = GridCell(index / rows, index % rows)
    fun indexOf(cell: GridCell, rows: Int) = cell.col * rows + cell.row

    /**
     * Where every icon goes. Auto arrange fills cells in list order; otherwise saved places are kept
     * (if still on screen and not taken) and the rest fill the first free cells in list order.
     */
    fun layout(ids: List<String>, saved: Map<String, GridCell>, rows: Int, cols: Int, auto: Boolean): Map<String, GridCell> {
        if (auto) return ids.withIndex().associate { (i, id) -> id to cellOf(i, rows) }
        val result = LinkedHashMap<String, GridCell>()
        val taken = HashSet<GridCell>()
        ids.forEach { id ->
            val cell = saved[id]
            if (cell != null && cell.col in 0 until cols && cell.row in 0 until rows && taken.add(cell)) result[id] = cell
        }
        var next = 0
        ids.forEach { id ->
            if (id in result) return@forEach
            // Past the last column, icons keep going to the right (the desktop scrolls nothing, but nothing is lost)
            while (cellOf(next, rows) in taken) next++
            val cell = cellOf(next, rows)
            taken += cell
            result[id] = cell
        }
        return result
    }

    /** The cell under a point of the icon area. */
    fun cellAt(x: Dp, y: Dp, cell: DpSize, rows: Int, cols: Int) = GridCell(
        (x / cell.width).toInt().coerceIn(0, cols - 1),
        (y / cell.height).toInt().coerceIn(0, rows - 1)
    )

    /** Drops [id] on [target]: there if free, else on the free cell nearest to it. */
    fun drop(layout: Map<String, GridCell>, id: String, target: GridCell, rows: Int, cols: Int): Map<String, GridCell> {
        val taken = layout.filterKeys { it != id }.values.toSet()
        val cell = if (target !in taken) target else {
            (0 until cols).flatMap { c -> (0 until rows).map { r -> GridCell(c, r) } }
                .filter { it !in taken }
                .minByOrNull { (it.col - target.col) * (it.col - target.col) + (it.row - target.row) * (it.row - target.row) }
                ?: layout[id] ?: target
        }
        return layout + (id to cell)
    }

    /** Auto arrange: moving an icon puts it at the dropped place in the order, shifting the others. */
    fun <T> reorder(items: List<T>, from: Int, to: Int): List<T> {
        if (from !in items.indices) return items
        val list = items.toMutableList()
        val item = list.removeAt(from)
        list.add(to.coerceIn(0, list.size), item)
        return list
    }
}
