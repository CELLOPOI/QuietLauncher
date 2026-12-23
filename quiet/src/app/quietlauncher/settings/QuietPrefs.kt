package app.quietlauncher.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import kotlin.properties.PropertyDelegateProvider
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class QuietPrefs(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences("quiet_settings", Context.MODE_PRIVATE)
    internal val revision = mutableIntStateOf(0)
    internal val defaults = mutableMapOf<String, Any>()

    var theme by setting("system")
    var iconPack by setting("me.morirain.dev.iconpack.pure")
    var iconMask by setting(true)
    var folderColumns by setting(4)
    var folderRows by setting(4)
    var folderLabels by setting(true)
    var folderVertical by setting(false)
    var folderImmersive by setting(false)
    var folderColor by setting(0)

    var homeColumns by setting(5)
    var homeRows by setting(7)
    var homeSize by setting(100)
    var homeLabels by setting(true)
    var homeMarginX by setting(1)
    var homeMarginY by setting(1)
    var halfGrid by setting(true)
    var dockEnabled by setting(true)
    var dockSlots by setting(5)
    var dockPages by setting(1)
    var dockMatch by setting(true)
    var dockSize by setting(100)
    var dockLabels by setting(false)
    var dockBackground by setting(false)
    var dockMarginX by setting(0)
    var dockMarginY by setting(3)
    var dockLoop by setting(false)
    var dockColor by setting(-1)
    var dockAlpha by setting(30)
    var dockRadius by setting(24)
    var layoutLocked by setting(false)
    var homeSearch by setting("none")
    var wallpaperMode by setting("on")
    var wallpaperOffset by setting(50)
    var dockOverlay by setting(false)
    var widgetRadius by setting(16)
    var addNewApps by setting(false)
    var widgetOverlap by setting(false)
    var placeOverlap by setting(false)
    var edgeShadow by setting(false)
    var swipeHint by setting(false)
    var homeLoop by setting(false)
    var indicator by setting("line")
    var homeEffect by setting("simple")

    var drawerColumns by setting(5)
    var drawerRows by setting(6)
    var drawerMatch by setting(true)
    var drawerSize by setting(100)
    var drawerLabels by setting(true)
    var drawerStyle by setting("grid")
    var drawerEffect by setting("simple")
    var drawerLoop by setting(false)
    var isolateTabs by setting(true)
    var searchPosition by setting("top")
    var autoKeyboard by setting(false)
    var pullSearch by setting(false)
    var fastScroll by setting(true)
    var autoClose by setting(false)
    var savePosition by setting(false)
    var drawerTransition by setting("slide")
    var drawerOpen by setting("swipe")
    var drawerColor by setting(0)
    var searchColor by setting(0)
    var scrollColor by setting(0)
    var drawerOpacity by setting(100)
    var tabsPosition by setting("none")
    var foldersFirst by setting(false)
    var frequentApps by setting(false)
    var frequentShortcuts by setting(false)
    var smartFolders by setting(false)
    var workTab by setting(true)
    var oneRow by setting(false)

    var homeLabelSize by setting(13)
    var homeLabelFont by setting("sans-serif")
    var homeLabelColor by setting(0)
    var homeLabelShadow by setting(true)
    var homeLabelSingle by setting(true)
    var dockLabelSize by setting(13)
    var dockLabelFont by setting("sans-serif")
    var dockLabelColor by setting(0)
    var dockLabelShadow by setting(true)
    var dockLabelSingle by setting(true)
    var drawerLabelSize by setting(13)
    var drawerLabelFont by setting("sans-serif")
    var drawerLabelColor by setting(0)
    var drawerLabelShadow by setting(false)
    var drawerLabelSingle by setting(true)

    // 属性名也是持久化键，改名时需同步迁移。一次网格修改必须原子写入行、列。
    fun setGrid(columns: KProperty<*>, rows: KProperty<*>, x: Int, y: Int) {
        prefs.edit().putInt(columns.name, x).putInt(rows.name, y).apply()
    }

    private fun <T : Any> setting(default: T) =
        PropertyDelegateProvider<QuietPrefs, ReadWriteProperty<QuietPrefs, T>> { _, key ->
            defaults[key.name] = default
            Preference(default)
        }

    private inner class Preference<T : Any>(private val default: T) : ReadWriteProperty<QuietPrefs, T> {
        @Suppress("UNCHECKED_CAST")
        override fun getValue(thisRef: QuietPrefs, property: KProperty<*>): T {
            revision.intValue
            return when (default) {
                is String -> prefs.getString(property.name, default) ?: default
                is Boolean -> prefs.getBoolean(property.name, default)
                is Int -> prefs.getInt(property.name, default)
                else -> error("Unsupported preference")
            } as T
        }

        override fun setValue(thisRef: QuietPrefs, property: KProperty<*>, value: T) {
            val editor = prefs.edit()
            when (value) {
                is String -> editor.putString(property.name, value)
                is Boolean -> editor.putBoolean(property.name, value)
                is Int -> editor.putInt(property.name, value)
                else -> error("Unsupported preference")
            }
            editor.apply()
        }
    }
}
