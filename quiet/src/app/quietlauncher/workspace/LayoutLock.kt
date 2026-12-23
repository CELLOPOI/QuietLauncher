package app.quietlauncher.workspace

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/** 临时放行只存在于当前进程，进程回收后自动恢复原来的锁定状态。 */
object LayoutLock {
    @Volatile private var unlocked = false
    @Volatile private var untilScreenOff = false
    private var receiver: BroadcastReceiver? = null
    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "layoutLocked") reset()
    }

    @JvmStatic
    fun isLocked(context: Context): Boolean = WorkspaceStyle.prefs(context).layoutLocked && !unlocked

    fun unlock(context: Context, untilScreenOff: Boolean) {
        val app = context.applicationContext
        if (receiver == null) {
            WorkspaceStyle.prefs(app).prefs.registerOnSharedPreferenceChangeListener(listener)
            receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_OFF) reset()
                }
            }.also {
                ContextCompat.registerReceiver(app, it, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
            }
        }
        this.untilScreenOff = untilScreenOff
        unlocked = true
    }

    @JvmStatic
    fun onLaunch() {
        if (!untilScreenOff) reset()
    }

    @JvmStatic
    fun reset() {
        unlocked = false
    }
}
