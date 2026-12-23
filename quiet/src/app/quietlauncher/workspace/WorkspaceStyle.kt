package app.quietlauncher.workspace

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.graphics.Typeface
import android.util.DisplayMetrics
import android.util.TypedValue
import android.widget.TextView
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.DeviceProfile
import com.android.launcher3.deviceprofile.AllAppsProfile
import kotlin.math.roundToInt

object WorkspaceStyle {
    @Volatile private var settings: QuietPrefs? = null

    @JvmStatic
    fun prefs(context: Context): QuietPrefs = settings ?: QuietPrefs(context.applicationContext).also {
        settings = it
    }

    private fun margin(index: Int, auto: Int = 0): Int = when (index) {
        1 -> 0
        2 -> 4
        3 -> 8
        4 -> 16
        else -> auto
    }

    @JvmStatic
    fun configure(context: Context, profile: DeviceProfile, metrics: DisplayMetrics, insets: Rect): AllAppsProfile {
        val q = prefs(context)
        fun dp(v: Float) = (v * metrics.density).roundToInt()
        fun sp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v.toFloat(), metrics)
        fun icon(percent: Int) = dp(48f * percent / 100f)
        val width = profile.deviceProperties.availableWidthPx
        val height = profile.deviceProperties.heightPx
        val gap = dp(4f)
        val drawerSide = dp(8f)
        val drawerWidth = (width - drawerSide * 2) / q.drawerColumns
        val drawerText = if (q.drawerLabels) sp(q.drawerLabelSize) else 0f
        val drawerIcon = icon(if (q.drawerMatch) q.homeSize else q.drawerSize)
            .coerceAtMost((drawerWidth - gap).coerceAtLeast(1))
        val drawerMin = drawerIcon + gap + (drawerText * if (q.drawerLabelSingle) 1.3f else 2.6f).roundToInt()
        val drawerHeight = ((height - dp(90.5f)) / q.drawerRows).coerceAtLeast(drawerMin)
        profile.allAppsPadding.left = drawerSide
        profile.allAppsPadding.right = drawerSide
        profile.allAppsLeftRightMargin = 0
        if (!profile.isVerticalBarLayout) {
            val side = dp(margin(q.homeMarginX, 8).toFloat())
            val vertical = dp(margin(q.homeMarginY, 8).toFloat())
            val dockSide = dp(margin(q.dockMarginX).toFloat())
            val dockExtra = dp(margin(q.dockMarginY, 8).toFloat())
            val dockLabel = if (q.dockLabels) (sp(q.dockLabelSize) * if (q.dockLabelSingle) 1.3f else 2.6f).roundToInt() + gap else 0
            profile.numShownHotseatIcons = q.dockSlots
            profile.hotseatBorderSpace = 0
            profile.quietDockSize = icon(if (q.dockMatch) q.homeSize else q.dockSize)
                .coerceAtMost(((width - 2 * dockSide) / q.dockSlots - gap).coerceAtLeast(1))
            profile.hotseatCellHeightPx = profile.quietDockSize + dockLabel
            val pager = if (q.dockPages > 1) dp(8f) else 0
            val searchTop = if (q.homeSearch == "always") dp(56f) else 0
            val searchAbove = if (q.dockEnabled && q.homeSearch == "above") dp(56f) else 0
            val searchBelow = if (q.dockEnabled && q.homeSearch == "below") dp(64f) else 0
            profile.hotseatBarSizePx = if (q.dockEnabled) {
                profile.hotseatCellHeightPx + dockExtra * 2 + pager + searchBelow + (insets.bottom - dp(24f)).coerceAtLeast(0)
            } else 0
            profile.cellLayoutPaddingPx.setEmpty()
            profile.cellLayoutBorderSpacePx.set(0, 0)
            // 仅允许覆盖末行底部的空白；不能把图标中心和文字压到可点击的 Dock 下。
            val overlap = if (q.dockOverlay && q.dockEnabled && searchAbove == 0)
                minOf(dp(12f), (height / q.homeRows / 8), dockExtra) else 0
            profile.workspacePadding.set(side, vertical + searchTop, side,
                vertical + searchAbove + (profile.hotseatBarSizePx - insets.bottom - overlap).coerceAtLeast(0))
            val cellWidth = (width - 2 * side) / q.homeColumns
            val cellHeight = (height - insets.top - insets.bottom -
                profile.workspacePadding.top - profile.workspacePadding.bottom) / q.homeRows
            val label = if (q.homeLabels) sp(q.homeLabelSize).roundToInt() else 0
            val labelHeight = if (label == 0) 0 else gap + (label * if (q.homeLabelSingle) 1.3f else 2.6f).roundToInt()
            profile.iconTextSizePx = label
            profile.iconDrawablePaddingPx = if (label > 0) gap else 0
            profile.iconSizePx = minOf(icon(q.homeSize), cellWidth - gap, cellHeight - labelHeight).coerceAtLeast(1)
            profile.iconCenterVertically = false
            profile.cellYPaddingPx = -1
            profile.workspaceCellPaddingXPx = dp(1f)
            profile.cellWidthPx = cellWidth
            profile.cellHeightPx = profile.iconSizePx + labelHeight
        } else {
            profile.quietDockSize = profile.iconSizePx
        }
        return AllAppsProfile(Point(), drawerHeight, drawerIcon, drawerText, gap,
            if (q.drawerLabelSingle) 1 else 2, drawerWidth)
    }

    @JvmStatic
    fun dockPadding(context: Context, insets: Rect): Rect {
        val q = prefs(context)
        val d = context.resources.displayMetrics.density
        val side = (margin(q.dockMarginX) * d).roundToInt()
        val bottom = (insets.bottom - 24f * d).roundToInt().coerceAtLeast(0)
        return Rect(side, 0, side, bottom + if (q.homeSearch == "below") (64f * d).roundToInt() else 0)
    }

    @JvmStatic
    fun label(view: TextView, kind: String, visible: Boolean): Int {
        val q = prefs(view.context)
        val p = q.prefs
        val single = p.getBoolean(kind + "LabelSingle", true)
        val color = p.getInt(kind + "LabelColor", 0)
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (visible) p.getInt(kind + "LabelSize", 13).toFloat() else 0f)
        view.typeface = Typeface.create(p.getString(kind + "LabelFont", "sans-serif"), Typeface.NORMAL)
        if (color != 0) view.setTextColor(color)
        else if (kind != "drawer") view.setTextColor(android.graphics.Color.WHITE)
        view.setSingleLine(single)
        view.maxLines = if (single) 1 else 2
        if (visible && p.getBoolean(kind + "LabelShadow", kind != "drawer")) {
            val d = view.resources.displayMetrics.density
            view.setShadowLayer(2f * d, 0f, d, 0x99000000.toInt())
        } else view.setShadowLayer(0f, 0f, 0f, 0)
        return if (visible) view.maxLines else 0
    }
}
