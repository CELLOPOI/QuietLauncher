package app.quietlauncher.icons

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.Drawable
import app.lawnchair.icons.ExtendedBitmapDrawable
import kotlin.math.roundToInt

/** 使用已安装图标包的 appfilter 资源，缺少遮罩时保留原图。 */
class IconLayers {
    var back: String? = null
    var mask: String? = null
    var front: String? = null
    var scale = 1f

    fun render(resources: Resources, source: Drawable, dpi: Int, load: (String) -> Drawable?): Drawable? {
        val stencil = mask?.let(load) ?: return null
        val size = (dpi * .32f).roundToInt().coerceIn(72, 384)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        output.density = dpi
        val canvas = Canvas(output)
        fun draw(drawable: Drawable, inset: Int = 0) {
            val original = Rect(drawable.bounds)
            try {
                drawable.setBounds(inset, inset, size - inset, size - inset)
                drawable.draw(canvas)
            } finally {
                drawable.bounds = original
            }
        }
        back?.let(load)?.let { draw(it) }
        val content = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), null)
        draw(source, (size * (1f - scale) / 2).roundToInt())
        val erase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        val clip = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), erase)
        draw(stencil)
        canvas.restoreToCount(clip)
        canvas.restoreToCount(content)
        front?.let(load)?.let { draw(it) }
        return ExtendedBitmapDrawable(resources, output, true)
    }
}
