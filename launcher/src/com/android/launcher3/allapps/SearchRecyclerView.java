// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
/*
 * Copyright (C) 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.allapps;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.util.Consumer;

import com.android.launcher3.views.RecyclerViewFastScroller;

/** A RecyclerView for AllApps Search results. */
public class SearchRecyclerView extends AllAppsRecyclerView {

    public SearchRecyclerView(Context context) {
        this(context, null);
    }

    public SearchRecyclerView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SearchRecyclerView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public SearchRecyclerView(Context context, AttributeSet attrs, int defStyleAttr,
            int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    protected void updatePoolSize() {
        // 键盘和结果区改变尺寸时也要保留一整屏，避免删字后反复构造图标。
        var prefs = app.quietlauncher.workspace.WorkspaceStyle.prefs(getContext());
        int count = prefs.getDrawerColumns() * (prefs.getDrawerRows() + 1);
        getRecycledViewPool().setMaxRecycledViews(AllAppsGridAdapter.VIEW_TYPE_ICON,
                Math.max(12, Math.min(count, 64)));
        getRecycledViewPool().setMaxRecycledViews(AllAppsGridAdapter.VIEW_TYPE_EMPTY_SEARCH, 1);
    }

    @Override
    public boolean supportsFastScrolling() {
        return false;
    }

    @Override
    public RecyclerViewFastScroller getScrollbar() {
        return null;
    }
}
