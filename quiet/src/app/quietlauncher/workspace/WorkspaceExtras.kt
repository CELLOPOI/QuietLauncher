package app.quietlauncher.workspace

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.Workspace
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.roundToInt

class WorkspaceExtras(private val launcher: Launcher, private val workspace: Workspace<*>) :
    StateManager.StateListener<LauncherState> {
    private val q = WorkspaceStyle.prefs(launcher)
    private val density = launcher.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).roundToInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shade by lazy {
        LinearGradient(0f, 0f, 0f, dp(66).toFloat(), 0x45000000, Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }
    private var search: TextView? = null

    fun attach() {
        val mode = q.homeSearch
        if (mode == "none" || mode == "widget" || launcher !is LawnchairLauncher || launcher.deviceProfile.isVerticalBarLayout ||
            (!q.dockEnabled && (mode == "above" || mode == "below"))
        ) return
        val top = mode == "always"
        val layer = launcher.dragLayer
        val params = BaseDragLayer.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            gravity = (if (top) Gravity.TOP else Gravity.BOTTOM) or Gravity.CENTER_HORIZONTAL
            leftMargin = dp(16)
            rightMargin = dp(16)
            if (top) {
                topMargin = dp(4)
            } else {
                ignoreInsets = true
                bottomMargin = if (mode == "above") launcher.deviceProfile.hotseatBarSizePx + dp(4)
                    else dp(12) + (layer.insets.bottom - dp(24)).coerceAtLeast(0)
            }
        }
        search = TextView(launcher).apply {
            text = "搜索应用"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xff202634.toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(0xeefdfbff.toInt())
            }
            setOnClickListener { launcher.openQuietSearch() }
            layer.addView(this, layer.indexOfChild(launcher.hotseat) + 1, params)
        }
        launcher.stateManager.addStateListener(this)
        update()
    }

    fun detach() {
        launcher.stateManager.removeStateListener(this)
        search?.let { v -> launcher.dragLayer.post { launcher.dragLayer.removeView(v) } }
        search = null
    }

    override fun onStateTransitionStart(toState: LauncherState) {
        search?.visibility = View.INVISIBLE
    }

    override fun onStateTransitionComplete(finalState: LauncherState) = update()

    fun update() {
        search?.visibility = if (launcher.isInState(LauncherState.NORMAL)) View.VISIBLE else View.INVISIBLE
    }

    fun draw(canvas: Canvas) {
        if (!launcher.isInState(LauncherState.NORMAL)) return
        val w = workspace.width.toFloat()
        val h = workspace.height.toFloat()
        if (q.edgeShadow) {
            paint.shader = shade
            canvas.drawRect(0f, 0f, w, dp(66).toFloat(), paint)
            canvas.save()
            canvas.translate(0f, h)
            canvas.scale(1f, -1f)
            canvas.drawRect(0f, 0f, w, dp(66).toFloat(), paint)
            canvas.restore()
            paint.shader = null
        }
        if (q.swipeHint && q.prefs.getString("drawerOpen", "swipe") == "swipe") {
            val x = w / 2
            val y = h - launcher.deviceProfile.hotseatBarSizePx - dp(16)
            paint.strokeWidth = 2f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = 0xe6ffffff.toInt()
            canvas.drawLine(x - dp(5), y, x, y - dp(4), paint)
            canvas.drawLine(x, y - dp(4), x + dp(5), y, paint)
        }
    }
}
