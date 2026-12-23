package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.icons.iconpack.CustomIconPack
import app.lawnchair.ui.preferences.iconPackIntents
import app.quietlauncher.catalog.CatalogApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val themes = mapOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色")
private const val PURE = "me.morirain.dev.iconpack.pure"

internal fun findPacks(context: Context): Map<String, String> {
    val pm = context.packageManager
    val installed = iconPackIntents.flatMap { pm.queryIntentActivities(it, 0) }
        .associate { it.activityInfo.packageName to it.loadLabel(pm).toString() }.toMutableMap()
    if (runCatching { pm.getApplicationInfo(PURE, 0) }.isSuccess) installed[PURE] = "Pure 轻雨"
    return installed.toList().sortedBy { it.second }.toMap()
}

@Composable
internal fun Appearance(state: SettingsState) {
    val p = state.prefs
    val active = p.iconPack.takeIf { it in state.packs }.orEmpty()
    Column(Modifier.locate("外观主题")) {
        Heading("外观主题")
        QuietChoice(themes.values.toList(), themes.keys.indexOf(p.theme).coerceAtLeast(0)) {
            p.theme = themes.keys.elementAt(it)
        }
    }
    Column(Modifier.locate("图标包")) {
        Group("图标包") {
            (state.packs + ("" to "系统默认")).entries.forEachIndexed { index, (key, label) ->
                if (index > 0) Rule()
                QuietRow(label, end = if (key == active) Mark.Tick else null) { p.iconPack = key }
            }
        }
    }
    if (active.isNotEmpty()) {
        Group { Toggle("未适配图标套用遮罩", p::iconMask) }
        key(active, state.refreshed) { IconExamples(state.apps, active) }
    } else if (p.iconPack.isNotEmpty()) {
        Footer("未安装所选图标包，暂用系统图标。重新安装后会自动恢复。")
    }
    Reset(state, Page.Look)
}

private data class IconSamples(val matched: Int, val icons: List<ImageBitmap>, val other: List<CatalogApp>)

@Composable
private fun IconExamples(apps: List<CatalogApp>?, pack: String) {
    val context = LocalContext.current
    val dpi = context.resources.displayMetrics.densityDpi
    val side = with(LocalDensity.current) { 34.dp.roundToPx() }
    if (apps == null) return
    val samples by produceState<IconSamples?>(null, pack, apps) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val theme = CustomIconPack(context.applicationContext, pack)
                theme.load()
                val (matched, other) = apps.partition { theme.getIcon(it.component) != null }
                val icons = matched.asSequence().mapNotNull { app ->
                    theme.getIcon(app.component)?.let { theme.getIcon(it, dpi) }
                        ?.toBitmap(side, side)?.asImageBitmap()
                }.take(5).toList()
                IconSamples(matched.size, icons, other.take(5))
            }.getOrNull()
        }
    }
    val loaded = samples ?: return
    if (loaded.icons.isNotEmpty()) Group("已匹配 · ${loaded.matched} 个") {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            loaded.icons.forEach { Image(it, null, Modifier.size(34.dp)) }
        }
    }
    if (loaded.other.isNotEmpty()) Group("未直接匹配 · 系统原图") {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            loaded.other.forEach { AppIcon(it, 34) }
        }
    }
}
