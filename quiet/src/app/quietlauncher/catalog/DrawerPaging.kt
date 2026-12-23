package app.quietlauncher.catalog

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.recyclerview.widget.RecyclerView
import app.quietlauncher.workspace.PageEffect
import kotlin.math.abs

/** 水平模式只替换当前一页的数据，复用 Launcher 原有的图标点击、长按和拖放。 */
internal class DrawerPaging(
    private val view: RecyclerView,
    private val effect: String,
    private val step: (Int) -> Boolean,
) : RecyclerView.SimpleOnItemTouchListener(), View.OnAttachStateChangeListener {
    private val slop = ViewConfiguration.get(view.context).scaledPagingTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var active = false
    private var animator: ValueAnimator? = null

    init {
        view.addOnItemTouchListener(this)
        view.addOnAttachStateChangeListener(this)
        ViewCompat.replaceAccessibilityAction(view, AccessibilityActionCompat.ACTION_SCROLL_FORWARD, "下一页") { _, _ -> step(1) }
        ViewCompat.replaceAccessibilityAction(view, AccessibilityActionCompat.ACTION_SCROLL_BACKWARD, "上一页") { _, _ -> step(-1) }
    }

    fun release() {
        animator?.cancel()
        view.removeOnItemTouchListener(this)
        view.removeOnAttachStateChangeListener(this)
        ViewCompat.removeAccessibilityAction(view, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        ViewCompat.removeAccessibilityAction(view, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
    }

    override fun onViewAttachedToWindow(v: View) = Unit

    override fun onViewDetachedFromWindow(v: View) {
        active = false
        animator?.cancel()
    }

    override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                downX = e.x
                downY = e.y
                active = true
            }
            MotionEvent.ACTION_MOVE -> if (active) {
                val dx = abs(e.x - downX)
                val dy = abs(e.y - downY)
                if (dy > slop && dy > dx) active = false
                if (dx > slop && dx > dy * 1.3f) {
                    rv.parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> active = false
        }
        return false
    }

    override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_CANCEL || e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) active = false
        if (!active || e.actionMasked != MotionEvent.ACTION_UP) return
        active = false
        val dx = e.x - downX
        if (abs(dx) < maxOf(slop.toFloat(), rv.width * .08f)) return
        val direction = if (dx < 0) 1 else -1
        if (!step(direction) || !ValueAnimator.areAnimatorsEnabled() || effect == "none") return
        val originalClip = rv.clipBounds
        fun transform(progress: Float) {
            PageEffect.transform(rv, progress, effect)
            rv.translationX += progress * rv.width
            if (rv.clipBounds == null) rv.clipBounds = originalClip
        }
        animator = ValueAnimator.ofFloat(direction.toFloat(), 0f).apply {
            duration = 200
            addUpdateListener { transform(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    transform(0f)
                    animator = null
                }
            })
            start()
        }
    }
}
