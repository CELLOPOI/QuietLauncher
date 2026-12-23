// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
package app.lawnchair.search

import com.android.launcher3.BubbleTextView
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.search.DefaultSearchAdapterProvider
import com.android.launcher3.allapps.search.AllAppsSearchUiDelegate
import com.android.launcher3.allapps.search.SearchAdapterProvider
import com.android.launcher3.views.ActivityContext

class LawnchairSearchUiDelegate(private val appsView: ActivityAllAppsContainerView<*>) : AllAppsSearchUiDelegate(appsView) {

    override fun createMainAdapterProvider(): SearchAdapterProvider<*> {
        return object : DefaultSearchAdapterProvider(ActivityContext.lookupContext(appsView.context)) {
            override fun getHighlightedItem() =
                appsView.mSearchRecyclerView.findViewHolderForAdapterPosition(0)?.itemView as? BubbleTextView

            override fun launchHighlightedItem(): Boolean = highlightedItem?.performClick() == true
        }
    }
}
