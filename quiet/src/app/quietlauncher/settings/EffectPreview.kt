package app.quietlauncher.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.quietlauncher.workspace.PageEffect
import kotlin.reflect.KMutableProperty0

@Composable
internal fun EffectChoice(title: String, key: KMutableProperty0<String>) {
    var show by remember { mutableStateOf(false) }
    QuietRow(title, effects[key.get()].orEmpty()) { show = true }
    if (!show) return
    var selected by remember { mutableStateOf(key.get()) }
    var replay by remember { mutableIntStateOf(0) }
    QuietSheet(title, { show = false }, selected != key.get(), "应用", {
        key.set(selected)
        show = false
    }, preview = {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(replay) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(720))
        }
        val c = colors
        Box(Modifier.fillMaxWidth().padding(horizontal = margin).padding(top = 12.dp)
            .background(c.card, RoundedCornerShape(14.dp)).padding(10.dp), Alignment.Center) {
            AndroidView(factory = { context ->
                FrameLayout(context).apply {
                    addView(SamplePage(context, c.secondary.toArgb()))
                    addView(SamplePage(context, c.accent.toArgb()))
                }
            }, modifier = Modifier.size(104.dp, 110.dp), update = { frame ->
                val offset = progress.value
                repeat(frame.childCount) { i ->
                    val page = frame.getChildAt(i)
                    val delta = i - offset
                    PageEffect.transform(page, delta, selected)
                    page.translationX += delta * frame.width
                }
            })
        }
    }) {
        Group {
            effects.entries.forEachIndexed { index, (effect, label) ->
                if (index != 0) Rule()
                QuietRow(label, end = if (effect == selected) Mark.Tick else null) {
                    selected = effect
                    replay++
                }
            }
        }
    }
}

// 与工作区共用页面变换，预览只在弹层内选中效果时播放一次。
private class SamplePage(context: Context, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    override fun onDraw(canvas: Canvas) {
        val cell = width / 4f
        val size = cell * .64f
        repeat(16) {
            val x = (it % 4 + .18f) * cell
            val y = (it / 4 + .18f) * cell
            canvas.drawRoundRect(x, y, x + size, y + size, size / 4, size / 4, paint)
        }
    }
}
