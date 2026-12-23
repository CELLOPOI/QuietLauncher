package app.quietlauncher.workspace

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.provider.BaseColumns
import android.util.Log
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.util.concurrent.Callable

/** 预览只读。提交时在 Launcher 模型队列中重新比对整份布局，拒绝覆盖预览之后的拖放。 */
class LayoutChange private constructor(internal val plan: GridPlan?, val error: String?) {
    val moved = plan?.visibleMoves?.size ?: 0
    val newPages = plan?.newPages ?: 0
    val summary: String = plan?.run {
        val screens = (snapshot.filterNot { it.dock }.map { it.screen } + 0).distinct().sorted()
        fun Placement.describe(spec: GridSpec): String {
            if (dock) return "底栏第${screen / spec.slots + 1}页第${screen % spec.slots + 1}位"
            fun cell(n: Int) = if (n % spec.unit == 0) "${n / spec.unit + 1}" else "${n / spec.unit + 1}.5"
            val page = screens.indexOf(screen) + 1
            if (page == 0) return "新页第${cell(x)}列第${cell(y)}行"
            return "第${page}页第${cell(x)}列第${cell(y)}行"
        }
        visibleMoves.take(4).joinToString("\n") {
            it.before.describe(old) + " → " + it.after.describe(target)
        } + if (moved > 4) "\n另有 ${moved - 4} 项" else ""
    }.orEmpty()

    fun apply(context: Context): Boolean = commit(context, false)

    fun undo(context: Context): Boolean = commit(context, true)

    private fun commit(context: Context, reverse: Boolean): Boolean {
        val p = plan ?: return false
        val from = if (reverse) p.target else p.old
        val to = if (reverse) p.old else p.target
        val expected = if (reverse) {
            val positions = p.moves.associate { it.after.id to it.after }
            p.snapshot.map { positions[it.id] ?: it }
        } else p.snapshot
        val app = context.applicationContext
        return runCatching {
            withDatabase(app) { db ->
                val prefs = QuietPrefs(app)
                if (prefs.layoutLocked || prefs.spec() != from) return@withDatabase false
                db.beginTransaction()
                try {
                    if (snapshot(db) != expected) return@withDatabase false
                    for (move in p.moves) {
                        val item = if (reverse) move.before else move.after
                        val values = ContentValues().apply {
                            put(Favorites.CONTAINER, if (item.dock) Favorites.CONTAINER_HOTSEAT else Favorites.CONTAINER_DESKTOP)
                            put(Favorites.SCREEN, item.screen)
                            put(Favorites.CELLX, item.x)
                            put(Favorites.CELLY, item.y)
                        }
                        check(db.update(Favorites.TABLE_NAME, values, "_id=?", arrayOf(item.id.toString())) == 1)
                    }
                    // SQLite 与 SharedPreferences 不能共用事务。若中途被回收，下次只信与坐标一同提交的规格。
                    check(prefs.prefs.edit().putBoolean(PENDING, true).commit())
                    db.execSQL("CREATE TABLE IF NOT EXISTS quiet_grid (id INTEGER PRIMARY KEY, cols INT, rows INT, half INT, slots INT, pages INT)")
                    with(to) {
                        db.execSQL("INSERT OR REPLACE INTO quiet_grid VALUES (1,?,?,?,?,?)",
                            arrayOf(cols, rows, if (half) 1 else 0, slots, pages))
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                prefs.store(to)
                MAIN_EXECUTOR.submit {
                    val state = LauncherAppState.getInstance(app)
                    // IDP 回调可能同步绑定工作区，必须先使旧坐标缓存失效。
                    state.model.forceReload()
                    state.invariantDeviceProfile.onConfigChanged(app)
                }.get()
                true
            }
        }.onFailure { Log.e(TAG, "Unable to apply grid", it) }.getOrDefault(false)
    }

    companion object {
        const val DATABASE = "quiet_workspace.db"
        private const val TAG = "QuietLayout"
        private const val PENDING = "pendingLayoutChange"

        private fun QuietPrefs.spec() = GridSpec(homeColumns, homeRows, halfGrid, dockSlots, dockPages)

        private fun QuietPrefs.store(spec: GridSpec) {
            prefs.edit().putInt("homeColumns", spec.cols).putInt("homeRows", spec.rows)
                .putBoolean("halfGrid", spec.half).putInt("dockSlots", spec.slots)
                .putInt("dockPages", spec.pages).remove(PENDING).commit()
        }

        fun recover(context: Context) {
            val prefs = QuietPrefs(context)
            if (!prefs.prefs.getBoolean(PENDING, false)) return
            val file = context.getDatabasePath(DATABASE)
            if (!file.exists()) return
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val exists = db.rawQuery("SELECT 1 FROM sqlite_master WHERE name='quiet_grid'", null)
                    .use { it.moveToFirst() }
                if (exists) {
                    db.rawQuery("SELECT cols,rows,half,slots,pages FROM quiet_grid WHERE id=1", null).use {
                        if (it.moveToFirst()) prefs.store(GridSpec(it.getInt(0), it.getInt(1), it.getInt(2) == 1, it.getInt(3), it.getInt(4)))
                    }
                } else prefs.prefs.edit().remove(PENDING).apply()
            }
        }

        fun preview(context: Context, cols: Int, rows: Int, half: Boolean, slots: Int, pages: Int): LayoutChange {
            val prefs = QuietPrefs(context)
            if (prefs.layoutLocked) return LayoutChange(null, "请先解除布局锁定")
            if (cols !in 2..12 || rows !in 2..12 || slots !in 1..12 || pages !in 1..5)
                return LayoutChange(null, "超出可用网格范围")
            val config = context.resources.configuration
            if (cols * 32 > config.screenWidthDp || rows * 44 > config.screenHeightDp - 64 ||
                slots * 32 > config.screenWidthDp
            ) return LayoutChange(null, "屏幕空间不足，请减少行列或底栏图标数")
            return runCatching {
                withDatabase(context.applicationContext) { db ->
                    val items = snapshot(db)
                    val old = prefs.spec()
                    val target = GridSpec(cols, rows, half, slots, pages)
                    if (items.any { it.width > cols || it.height > rows } ||
                        widgetsTooSmall(context, old, target, items)
                    ) {
                        LayoutChange(null, "现有小组件超出新网格，请先调整组件大小")
                    } else {
                        LayoutChange(GridPlan(old, target, items), null)
                    }
                }
            }.onFailure { Log.e(TAG, "Unable to preview grid", it) }
                .getOrElse { LayoutChange(null, "无法读取布局，请稍后再试") }
        }

        private fun widgetsTooSmall(
            context: Context,
            old: GridSpec,
            next: GridSpec,
            items: List<Placement>,
        ): Boolean {
            if (items.none { it.widget } || (old.cols >= next.cols && old.rows >= next.rows)) return false
            val profile = LauncherAppState.getIDP(context).getDeviceProfile(context)
            val padding = profile.widgetPadding
            val cell = profile.cellSize
            val manager = AppWidgetManager.getInstance(context)
            for (item in items) {
                if (!item.widget || item.widgetId < 0) continue
                val info = manager.getAppWidgetInfo(item.widgetId) ?: continue
                val x = if ((info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0)
                    info.minResizeWidth.coerceAtMost(info.minWidth) else info.minWidth
                val y = if ((info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0)
                    info.minResizeHeight.coerceAtMost(info.minHeight) else info.minHeight
                if (old.cols < next.cols &&
                    cell.x * old.cols / next.cols * item.width < x + padding.left + padding.right
                ) return true
                if (old.rows < next.rows &&
                    cell.y * old.rows / next.rows * item.height < y + padding.top + padding.bottom
                ) return true
            }
            return false
        }

        private fun <T> withDatabase(context: Context, block: (SQLiteDatabase) -> T): T =
            MODEL_EXECUTOR.submit(Callable {
                block(LauncherAppState.getInstance(context).model.modelDbController.db)
            }).get()

        private fun snapshot(db: SQLiteDatabase): List<Placement> = buildList {
            val columns = arrayOf(BaseColumns._ID, Favorites.CONTAINER, Favorites.SCREEN,
                Favorites.CELLX, Favorites.CELLY, Favorites.SPANX, Favorites.SPANY, Favorites.ITEM_TYPE, Favorites.APPWIDGET_ID)
            db.query(Favorites.TABLE_NAME, columns, "container IN (?,?)",
                arrayOf(Favorites.CONTAINER_DESKTOP.toString(), Favorites.CONTAINER_HOTSEAT.toString()),
                null, null, BaseColumns._ID).use { c ->
                while (c.moveToNext()) {
                    add(Placement(c.getInt(0), c.getInt(1) == Favorites.CONTAINER_HOTSEAT,
                        c.getInt(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6),
                        c.getInt(7) == Favorites.ITEM_TYPE_APPWIDGET || c.getInt(7) == Favorites.ITEM_TYPE_CUSTOM_APPWIDGET,
                        c.getInt(8)))
                }
            }
        }
    }
}
