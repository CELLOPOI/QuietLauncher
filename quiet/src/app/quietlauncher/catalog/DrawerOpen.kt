package app.quietlauncher.catalog

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Icon
import app.lawnchair.LawnchairLauncher
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.model.ItemInstallQueue
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.pm.PinRequestHelper

object DrawerOpen {
    private const val ID = "gesture:quiet_all_apps"
    private const val UNAVAILABLE = "暂时无法添加图标，仍可上滑打开"

    private fun hasIcon(launcher: Launcher): Boolean {
        fun matches(item: ItemInfo?) = item is WorkspaceItemInfo &&
            item.targetPackage == launcher.packageName && item.deepShortcutId == ID
        return launcher.workspace?.mapOverItems { item, _ ->
            matches(item) || (item is FolderInfo && item.getContents().any(::matches))
        } != null
    }

    fun requestIcon(context: Context): String? {
        val prefs = QuietPrefs(context)
        if (prefs.layoutLocked) return "请先解锁桌面布局"
        val home = context.getSystemService(RoleManager::class.java)
        if (home?.isRoleHeld(RoleManager.ROLE_HOME) != true) return "需先设为默认桌面"
        val launcher = Launcher.ACTIVITY_TRACKER.getCreatedContext<Launcher>() ?: return UNAVAILABLE
        if (launcher.isWorkspaceLoading) return UNAVAILABLE
        if (!hasIcon(launcher)) {
            // 仅向当前桌面自己的安装队列添加，不将固定请求交给其他桌面。
            try {
                val shortcut = ShortcutInfo.Builder(context, ID)
                    .setShortLabel("全部应用")
                    .setIcon(Icon.createWithResource(context, R.drawable.ic_apps))
                    .setIntent(Intent(context, LawnchairLauncher::class.java).apply {
                        action = Intent.ACTION_ALL_APPS
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    })
                    .build()
                val request = PinRequestHelper.createRequestForShortcut(context, shortcut) ?: return UNAVAILABLE
                val info = request.shortcutInfo ?: return UNAVAILABLE
                if (!request.isValid || !request.accept()) return UNAVAILABLE
                ItemInstallQueue.INSTANCE.get(context).queueItem(info)
            } catch (_: RuntimeException) {
                return UNAVAILABLE
            }
        }
        prefs.drawerOpen = "icon"
        return null
    }

    @JvmStatic
    fun allowSwipe(launcher: Launcher): Boolean =
        when (QuietPrefs(launcher).drawerOpen) {
            "icon" -> !hasIcon(launcher)
            "other" -> false
            else -> true
        }
}
