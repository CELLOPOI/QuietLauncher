// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
package app.lawnchair.allapps

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.text.Selection
import android.text.SpannableStringBuilder
import android.text.method.TextKeyListener
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.core.widget.addTextChangedListener
import androidx.core.view.doOnPreDraw
import app.lawnchair.launcher
import app.lawnchair.search.algorithms.LawnchairSearchAlgorithm
import app.quietlauncher.catalog.CatalogStore
import app.quietlauncher.catalog.DrawerTabs
import app.quietlauncher.catalog.GroupKind
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.Insettable
import com.android.launcher3.R
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.SearchUiManager
import com.android.launcher3.allapps.search.AllAppsSearchBarController
import com.android.launcher3.search.SearchCallback

class AllAppsSearchInput(context: Context, attrs: AttributeSet?) :
    FrameLayout(context, attrs), Insettable, SearchUiManager, SearchCallback<AdapterItem>,
    AllAppsStore.OnUpdateListener {

    private val launcher = context.launcher
    private val settings = QuietPrefs(context)
    // 仅显式启动的调试会话采样，不记录关键词、应用名或个人标识。
    private val samples = java.util.concurrent.ConcurrentLinkedQueue<Long>()
    private val measure get() = com.android.launcher3.BuildConfig.DEBUG &&
        launcher.intent?.getBooleanExtra("quiet_measure_search", false) == true

    fun dumpTiming(writer: java.io.PrintWriter) {
        if (!measure) return
        writer.println("QuietTiming: " + samples.joinToString(","))
    }

    private var changedAt = 0L
    private val searchBarController = AllAppsSearchBarController()
    private val searchQueryBuilder = SpannableStringBuilder().apply { Selection.setSelection(this, 0) }
    private lateinit var apps: LawnchairAlphabeticalAppsList<*>
    private lateinit var appsView: ActivityAllAppsContainerView<*>
    private lateinit var input: FallbackSearchInputView
    private lateinit var action: TextView
    private val hasTabs = CatalogStore(context).snapshot().groups.any { it.kind == GroupKind.TAB }
    private val atBottom = settings.searchPosition == "bottom"
    private val temporary = settings.searchPosition == "none"
    private val dark = settings.theme == "dark" || (settings.theme == "system" &&
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

    override fun onFinishInflate() {
        super.onFinishInflate()
        input = findViewById(R.id.input)
        val fill = settings.searchColor.takeIf { it != 0 } ?: if (dark) 0xff323b52.toInt() else 0xffd8e2ff.toInt()
        val ink = if (android.graphics.Color.luminance(fill) < .35f) 0xfff3f4f6.toInt() else 0xff263454.toInt()
        input.setTextColor(ink)
        input.setHintTextColor(androidx.core.graphics.ColorUtils.setAlphaComponent(ink, 180))
        input.hint = "搜索应用"
        input.background = GradientDrawable().apply { setColor(fill); cornerRadius = dp(22).toFloat() }
        input.setPadding(dp(20), 0, dp(48), 0)
        action = TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 23f
            setTextColor(ink)
            isFocusable = true
            setOnClickListener {
                when {
                    !input.text.isNullOrEmpty() -> {
                        input.requestFocus()
                        input.text?.clear()
                        input.showKeyboard()
                    }
                    temporary -> DrawerTabs.showMenu(launcher, this, Runnable { openSearch() })
                    else -> DrawerTabs.showMenu(launcher, this)
                }
            }
        }
        addView(action, LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = dp(12) })
        input.addTextChangedListener {
            changedAt = if (measure && !it.isNullOrBlank()) System.nanoTime() else 0L
            updateAction()
        }
        if (temporary) input.visibility = GONE
        updateAction()
        setOnClickListener { if (temporary && input.visibility == GONE) action.performClick() else openSearch() }
        if (atBottom) {
            setOnApplyWindowInsetsListener { _, insets ->
                val ime = insets.getInsets(WindowInsets.Type.ime()).bottom
                val bottom = (layoutParams as MarginLayoutParams).bottomMargin
                translationY = -maxOf(0, ime - bottom).toFloat()
                insets
            }
        }
    }

    private fun updateAction() {
        val clear = !input.text.isNullOrEmpty()
        action.text = if (clear) "×" else "⋮"
        action.contentDescription = if (clear) "清除" else "应用菜单"
        action.visibility = if (clear || temporary || hasTabs) VISIBLE else GONE
    }

    fun openSearch() {
        input.visibility = VISIBLE
        input.requestFocus()
        input.post { if (input.hasFocus()) input.showKeyboard() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (::appsView.isInitialized) appsView.appsStore.addUpdateListener(this)
    }

    override fun onDetachedFromWindow() {
        if (::appsView.isInitialized) appsView.appsStore.removeUpdateListener(this)
        super.onDetachedFromWindow()
    }

    override fun onAppsUpdated() = searchBarController.refreshSearchResult()
    override fun refreshResults() = onAppsUpdated()
    override fun getEditText() = input
    override fun setDirectFocus(directFocus: Boolean) {
        if (directFocus) input.visibility = VISIBLE
    }

    override fun resetSearch() {
        searchBarController.reset()
        if (temporary) input.visibility = GONE
    }

    override fun setInsets(insets: Rect) {
        val params = layoutParams as RelativeLayout.LayoutParams
        params.height = dp(56)
        if (atBottom) {
            params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            params.bottomMargin = insets.bottom + dp(4)
        } else {
            params.topMargin = insets.top + dp(10)
        }
        requestLayout()
    }

    override fun initializeSearch(appsView: ActivityAllAppsContainerView<*>) {
        apps = appsView.searchResultList as LawnchairAlphabeticalAppsList<*>
        this.appsView = appsView
        val algorithm = LawnchairSearchAlgorithm.create(context)
        searchBarController.initialize(
            algorithm,
            input,
            launcher,
            this,
        )
        input.initialize(appsView)
        input.setOnBackKeyListener {
            if (input.text.isNullOrEmpty()) launcher.stateManager.goToState(com.android.launcher3.LauncherState.NORMAL)
            else input.hideKeyboard()
            true
        }
    }

    override fun preDispatchKeyEvent(event: KeyEvent) {
        // Determine if the key event was actual text, if so, focus the search bar and then dispatch
        // the key normally so that it can process this key event
        if (!searchBarController.isSearchFieldFocused && event.action == KeyEvent.ACTION_DOWN) {
            val unicodeChar = event.unicodeChar
            val isKeyNotWhitespace = unicodeChar > 0 &&
                !Character.isWhitespace(unicodeChar) &&
                !Character.isSpaceChar(unicodeChar)
            if (isKeyNotWhitespace) {
                val gotKey = TextKeyListener.getInstance().onKeyDown(input, searchQueryBuilder, event.keyCode, event)
                if (gotKey && searchQueryBuilder.isNotEmpty()) {
                    openSearch()
                }
            }
        }
    }

    override fun onSearchResult(query: String, items: ArrayList<AdapterItem>?) {
        if (items != null && input.text.toString().trim() == query) {
            apps.setSearchResults(items)
            notifyResultChanged()
            appsView.setSearchResults(items)
            val start = changedAt
            if (start != 0L) {
                changedAt = 0L
                appsView.mSearchRecyclerView.doOnPreDraw { list ->
                    if (list.isShown && input.text.toString().trim() == query) {
                        list.viewTreeObserver.registerFrameCommitCallback {
                            val micros = (System.nanoTime() - start) / 1000
                            samples.add(micros)
                            if (samples.size > 64) samples.poll()
                        }
                    }
                }
            }
        }
    }

    override fun clearSearchResult() {
        if (apps.setSearchResults(null)) {
            notifyResultChanged()
        }

        // Clear the search query
        searchQueryBuilder.clear()
        searchQueryBuilder.clearSpans()
        Selection.setSelection(searchQueryBuilder, 0)
        appsView.onClearSearchResult()
        appsView.floatingHeaderView?.setFloatingRowsCollapsed(false)
    }

    private fun notifyResultChanged() {
        appsView.mSearchRecyclerView.onSearchResultsChanged()
    }

}
