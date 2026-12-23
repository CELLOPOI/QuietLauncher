package app.quietlauncher.workspace

import android.app.AlertDialog
import android.view.ViewGroup
import android.widget.Toast
import com.android.launcher3.AppWidgetResizeFrame
import com.android.launcher3.CellLayout
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.widget.LauncherAppWidgetHostView
import java.lang.ref.WeakReference

object WidgetLayers {
    private var pendingDrag = WeakReference<LauncherAppWidgetHostView>(null)

    private val LauncherAppWidgetHostView.key get() = "widgetLayer_$appWidgetId"

    @JvmStatic
    fun restore(view: LauncherAppWidgetHostView) {
        view.translationZ = WorkspaceStyle.prefs(view.context).prefs.getInt(view.key, 0).toFloat()
    }

    @JvmStatic
    fun select(view: LauncherAppWidgetHostView): Boolean {
        if (pendingDrag.get() === view) {
            pendingDrag.clear()
            return false
        }
        val parent = view.parent as? ViewGroup ?: return false
        val layout = parent.parent as? CellLayout ?: return false
        val context = view.context
        val lp = view.layoutParams as? CellLayoutLayoutParams ?: return false
        val layers = (0 until parent.childCount).mapNotNull { parent.getChildAt(it) as? LauncherAppWidgetHostView }
            .filter {
                val b = it.layoutParams as CellLayoutLayoutParams
                b.cellX < lp.cellX + lp.cellHSpan && lp.cellX < b.cellX + b.cellHSpan &&
                    b.cellY < lp.cellY + lp.cellVSpan && lp.cellY < b.cellY + b.cellVSpan
            }.sortedByDescending { it.translationZ }
        if (layers.size < 2) return false
        val labels = layers.mapIndexed { i, widget ->
            val title = widget.appWidgetInfo?.loadLabel(context.packageManager) ?: "小组件"
            "第 ${i + 1} 层    $title"
        }
        AlertDialog.Builder(context).setTitle("选择小组件").setItems(labels.toTypedArray()) { _, index ->
            val target = layers[index]
            if (!target.isAttachedToWindow || LayoutLock.isLocked(context)) return@setItems
            AlertDialog.Builder(context).setTitle(labels[index])
                .setItems(arrayOf("置顶", "置底", "调整大小", "移动或移除")) { _, action ->
                    if (target.isAttachedToWindow && !LayoutLock.isLocked(context)) {
                        if (action == 2) {
                            AppWidgetResizeFrame.showForWidget(target, layout)
                        } else {
                            val ordered = layers.toMutableList().also { it.remove(target) }
                            if (action == 1) ordered.add(target) else ordered.add(0, target)
                            val editor = WorkspaceStyle.prefs(context).prefs.edit()
                            ordered.forEachIndexed { i, widget ->
                                val level = ordered.size - i
                                widget.translationZ = level.toFloat()
                                editor.putInt(widget.key, level)
                            }
                            editor.apply()
                            if (action == 3) {
                                pendingDrag = WeakReference(target)
                                Toast.makeText(context, "再次长按即可拖动或移除", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }.show()
        }.setNegativeButton(android.R.string.cancel, null).show()
        return true
    }
}
