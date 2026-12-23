package app.quietlauncher.catalog

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.Launcher

class DrawerTabs(context: Context) : HorizontalScrollView(context),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private val store = CatalogStore(context)
    private val settings = QuietPrefs(context)
    private val strip = LinearLayout(context)
    private val density = resources.displayMetrics.density
    private fun dp(n: Int) = (density * n + .5f).toInt()
    private val isNight get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES

    val position: String
        get() = if (store.snapshot().groups.any { it.kind == GroupKind.TAB }) settings.tabsPosition else "none"

    init {
        isHorizontalScrollBarEnabled = false
        strip.gravity = Gravity.CENTER_VERTICAL
        strip.setPadding(dp(8), 0, dp(8), 0)
        addView(strip, LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        refresh()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
        refresh()
    }

    override fun onDetachedFromWindow() {
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        settings.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onDetachedFromWindow()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
        if (key == "state" || key == ACTIVE || key == "tabsPosition") refresh()
    }

    fun refresh() {
        strip.removeAllViews()
        visibility = if (position == "none") GONE else VISIBLE
        if (visibility == GONE) return
        val active = selected(store)
        for ((id, name) in choices(store)) {
            val label = TextView(context).apply {
                text = name
                textSize = 15f
                setSingleLine(true)
                gravity = Gravity.CENTER
                setPadding(dp(16), 0, dp(16), 0)
                minWidth = dp(48)
                isSelected = active == id
                if (isSelected) {
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(if (isNight) 0xff3cc7ba.toInt() else 0xff0f6e66.toInt())
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(if (isNight) 0xff183835.toInt() else 0xffdff2f0.toInt())
                    }.let { android.graphics.drawable.InsetDrawable(it, 0, dp(6), 0, dp(6)) }
                }
                setOnClickListener { select(context, id) }
            }
            strip.addView(label, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
            if (active == id) label.post {
                if (label.parent === strip) label.requestRectangleOnScreen(
                    android.graphics.Rect(0, 0, label.width, label.height), true,
                )
            }
        }
    }

    companion object {
        internal const val ACTIVE = "activeTab"
        internal const val PAGE = "drawerPage"

        private fun choices(store: CatalogStore) = listOf(null to "全部应用") +
            store.snapshot().groups.filter { it.kind == GroupKind.TAB }.map { it.id to it.name }

        internal fun selected(store: CatalogStore): String? =
            store.prefs.getString(ACTIVE, null)?.takeIf { id ->
                store.snapshot().groups.any { it.kind == GroupKind.TAB && it.id == id }
            }

        private fun select(context: Context, id: String?) {
            navigate(CatalogStore(context), DrawerPage(id, 0))
            (context as? Launcher)?.appsView?.activeRecyclerView?.scrollToPosition(0)
        }

        internal fun navigate(store: CatalogStore, target: DrawerPage) {
            store.prefs.edit().putString(ACTIVE, target.tab).putInt(PAGE, target.page).apply()
        }

        @JvmStatic
        fun reset(context: Context) {
            navigate(CatalogStore(context), DrawerPage(null, 0))
        }

        @JvmStatic
        @JvmOverloads
        fun showMenu(context: Context, anchor: View, openSearch: Runnable? = null): Boolean {
            val store = CatalogStore(context)
            val tabs = choices(store)
            if (tabs.size == 1 && openSearch == null) return false
            val popup = PopupMenu(context, anchor)
            if (openSearch != null) {
                popup.menu.add("搜索应用").setOnMenuItemClickListener {
                    openSearch.run()
                    true
                }
            }
            if (tabs.size > 1) {
                val active = selected(store)
                for ((id, name) in tabs) {
                    popup.menu.add(1, popup.menu.size() + 1, 0, name).apply {
                        isCheckable = true
                        isChecked = active == id
                        setOnMenuItemClickListener {
                            select(context, id)
                            true
                        }
                    }
                }
                popup.menu.setGroupCheckable(1, true, true)
            }
            popup.show()
            return true
        }
    }
}
