// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
package app.lawnchair

import android.os.CancellationSignal
import android.view.WindowInsets
import android.view.animation.Interpolator
import androidx.core.view.WindowInsetsCompat
import com.android.app.animation.Interpolators
import com.android.launcher3.LauncherState
import com.android.launcher3.Utilities
import com.android.launcher3.anim.AnimatedFloat
import com.android.launcher3.anim.AnimatorListeners.forEndCallback
import com.android.launcher3.anim.AnimatorListeners.forSuccessCallback
import com.android.launcher3.anim.PendingAnimation
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.states.StateAnimationConfig

class SearchBarStateHandler(private val launcher: LawnchairLauncher) : StateManager.StateHandler<LauncherState> {

    // 打开抽屉时的焦点由 LawnchairLauncher 在过渡完成后处理。
    override fun setState(state: LauncherState) = Unit

    override fun setStateWithAnimation(
        toState: LauncherState,
        config: StateAnimationConfig,
        animation: PendingAnimation,
    ) {
        if (shouldAnimateKeyboardHide(toState)) {
            if (Utilities.ATLEAST_R) {
                val handler = SearchBarInsetsHandler(launcher.allAppsController.shiftRange)
                val cancellationSignal = CancellationSignal()
                val windowInsetsController = launcher.appsView.windowInsetsController
                windowInsetsController?.controlWindowInsetsAnimation(
                    WindowInsets.Type.ime(),
                    -1,
                    Interpolators.LINEAR,
                    cancellationSignal,
                    handler,
                )
                animation.setFloat(
                    handler.progress,
                    AnimatedFloat.VALUE,
                    1f,
                    Interpolators.DECELERATE_1_7,
                )
                animation.addListener(
                    forEndCallback(
                        Runnable {
                            handler.onAnimationEnd()
                            cancellationSignal.cancel()
                        },
                    ),
                )
            } else {
                animation.addListener(
                    forSuccessCallback {
                        launcher.appsView.searchUiManager.editText?.hideKeyboard()
                    },
                )
            }
        }
    }

    private fun shouldAnimateKeyboardHide(toState: LauncherState): Boolean {
        val windowInsets = launcher.rootView.rootWindowInsets ?: return false
        val rootWindowInsets = WindowInsetsCompat.toWindowInsetsCompat(windowInsets)
        val keyboardVisible = rootWindowInsets.isVisible(WindowInsetsCompat.Type.ime())

        // Keyboard is visible, AND you are in AllApps and going somewhere else that isn't AllApps!
        return keyboardVisible && launcher.isInState(LauncherState.ALL_APPS) && toState != LauncherState.ALL_APPS
    }
}
