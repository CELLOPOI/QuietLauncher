package app.quietlauncher.workspace

import android.animation.ValueAnimator
import android.graphics.Rect
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt

/** 在绘制的页面上变换，页面内部的格位和保存坐标保持不变。 */
object PageEffect {
    @JvmStatic
    fun transform(view: View, progress: Float, effect: String) = with(view) {
        val p = if (ValueAnimator.areAnimatorsEnabled()) progress.coerceIn(-1f, 1f) else 0f
        val d = abs(p)
        val w = width.toFloat()
        val h = height.toFloat()
        val edge = if (p < 0f) w else 0f
        pivotX = w / 2
        pivotY = h / 2
        cameraDistance = w * 7
        translationX = 0f
        rotation = 0f
        rotationX = 0f
        rotationY = 0f
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        clipBounds = null
        if (p != 0f) {
            when (effect) {
                "none" -> {
                    translationX = -p * w
                    alpha = if (p in -0.5f..<0.5f) 1f else 0f
                }
                "cube" -> {
                    pivotX = edge
                    rotationY = p * 90f
                }
                "stack" -> if (p > 0f) {
                    translationX = -p * w
                    scaleX = 1f - d * .16f
                    scaleY = scaleX
                    alpha = 1f - d
                }
                "tablet" -> rotationY = -32f * p
                "revolve" -> {
                    pivotX = 0f
                    rotationY = -90f * p
                    alpha = 1f - d
                }
                "flipX", "flipY" -> {
                    translationX = -p * w
                    if (effect == "flipX") rotationY = 180f * p else rotationX = 180f * p
                    alpha = if (d < .5f) 1f else 0f
                }
                "depth" -> {
                    scaleX = 1f - p * .28f
                    scaleY = scaleX
                    alpha = 1f - d
                }
                "accordion" -> {
                    pivotX = edge
                    scaleX = 1f - d
                }
                "glass" -> {
                    pivotX = edge
                    rotationY = -70f * p
                    alpha = 1f - .75f * d
                }
                "wipe" -> {
                    translationX = -p * w
                    if (p < 0f) clipBounds = Rect(0, 0, (w * (1f - d)).roundToInt(), height)
                    else clipBounds = Rect((w * d).roundToInt(), 0, width, height)
                }
                "zoomFade" -> {
                    translationX = -p * w
                    scaleX = 1f - d * .5f
                    scaleY = scaleX
                    alpha = 1f - d
                }
                "throw" -> {
                    pivotY = h
                    rotation = p * 26f
                    alpha = 1f - d
                }
                "zoom" -> {
                    scaleX = 1f - d * .26f
                    scaleY = scaleX
                }
            }
        }
    }
}
