/*
 * Copyright (C) 2015 The Android Open Source Project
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

import android.util.Log;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.RecyclerView.ViewHolder;

import com.android.launcher3.BuildConfig;
import com.android.launcher3.allapps.AlphabeticalAppsList.FastScrollSectionInfo;
import com.android.launcher3.util.ScrollableLayoutManager;
import com.android.launcher3.views.ActivityContext;

/** Owns section navigation only; touch scrolling and flinging keep RecyclerView's defaults. */
public class AllAppsFastScrollHelper {

    private static final String TAG = "AllAppsSectionScroll";
    private static final int MAX_SCROLL_DURATION_MS = 200;
    // Minimum speed in app rows per second (one app per row in list mode).
    private static final float MIN_APP_ROWS_PER_SECOND = 5f;
    private static final LinearInterpolator LINEAR = new LinearInterpolator();

    private final AllAppsRecyclerView mRv;
    private int mTargetFastScrollPosition = RecyclerView.NO_POSITION;
    private int mGeneration;
    private boolean mReleased;
    private boolean mAnimating;
    private int mRequestedDistance;
    private int mConsumedDistance;
    private ViewHolder mLastSelectedViewHolder;
    private ScrollableLayoutManager mRequestedLayoutManager;
    private Runnable mStartScroll;
    private RecyclerView.Adapter<?> mObservedAdapter;

    private final RecyclerView.AdapterDataObserver mDataObserver =
            new RecyclerView.AdapterDataObserver() {
                @Override
                public void onChanged() { cancel(true); }
                @Override
                public void onItemRangeChanged(int start, int count) { cancel(true); }
                @Override
                public void onItemRangeChanged(int start, int count, Object payload) {
                    cancel(true);
                }
                @Override
                public void onItemRangeInserted(int start, int count) { cancel(true); }
                @Override
                public void onItemRangeRemoved(int start, int count) { cancel(true); }
                @Override
                public void onItemRangeMoved(int from, int to, int count) { cancel(true); }
            };

    public AllAppsFastScrollHelper(AllAppsRecyclerView rv) {
        mRv = rv;
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int state) {
                if (state == RecyclerView.SCROLL_STATE_DRAGGING) {
                    cancel(false);
                } else if (state == RecyclerView.SCROLL_STATE_IDLE && mAnimating) {
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "finish generation=" + mGeneration
                                + " target=" + mTargetFastScrollPosition
                                + " requestedDy=" + mRequestedDistance
                                + " consumedDy=" + mConsumedDistance);
                    }
                    mAnimating = false;
                    finishSelection();
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (mAnimating) mConsumedDistance += dy;
            }
        });
    }

    void onAdapterChanged(RecyclerView.Adapter<?> adapter) {
        cancel(true);
        if (mObservedAdapter != null) {
            mObservedAdapter.unregisterAdapterDataObserver(mDataObserver);
        }
        mObservedAdapter = adapter;
        if (adapter != null) {
            adapter.registerAdapterDataObserver(mDataObserver);
        }
    }

    /** One pixel route, one linear animation: there is no seek phase or final deceleration. */
    public void smoothScrollToSection(FastScrollSectionInfo info) {
        if (mTargetFastScrollPosition == info.position) return;
        cancel(true);
        if (!(mRv.getLayoutManager() instanceof ScrollableLayoutManager lm)
                || mRv.getAdapter() == null || info.position < 0
                || info.position >= mRv.getAdapter().getItemCount()
                || !mRv.isAttachedToWindow()) return;

        // Also stop an ordinary fling before measuring from the current laid-out position.
        mRv.stopScroll();
        mTargetFastScrollPosition = info.position;
        mReleased = false;
        mRequestedLayoutManager = lm;
        int generation = mGeneration;
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "request generation=" + generation + " section=" + info.sectionName
                    + " target=" + info.position);
        }
        requestScrollStart(lm, info.position, generation);
    }

    private void requestScrollStart(ScrollableLayoutManager lm, int position, int generation) {
        lm.requestSectionScrollDistance(position, mRv.isAlphabetIndexBarEnabled(), ignored -> {
            if (generation != mGeneration) return;
            // onLayoutCompleted is still inside RecyclerView's layout critical section.
            mStartScroll = () -> {
                mStartScroll = null;
                if (generation != mGeneration || mRv.getLayoutManager() != lm
                        || !mRv.isAttachedToWindow()) return;
                // Never animate a distance captured before posting: layout/retargeting may
                // have changed the actual target position in the meantime.
                Integer dy = lm.recheckSectionScrollDistance(position);
                if (dy == null) {
                    requestScrollStart(lm, position, generation);
                    return;
                }
                if (dy == 0) {
                    finishSelection();
                    return;
                }
                int rowHeightPx = Math.max(1, ActivityContext.lookupContext(mRv.getContext())
                        .getDeviceProfile().allAppsCellHeightPx);
                float msPerPixel = 1000f / (MIN_APP_ROWS_PER_SECOND * rowHeightPx);
                int duration = Math.max(1, Math.min(MAX_SCROLL_DURATION_MS,
                        (int) Math.ceil(Math.abs((double) dy) * msPerPixel)));
                mRequestedDistance = dy;
                mConsumedDistance = 0;
                if (BuildConfig.DEBUG) {
                    View target = lm.findViewByPosition(position);
                    Log.d(TAG, "start generation=" + generation + " target=" + position
                            + " dy=" + dy + " duration=" + duration
                            + " targetTop=" + (target == null ? "offscreen"
                                    : Integer.toString(lm.getDecoratedTop(target)))
                            + " paddingTop=" + mRv.getPaddingTop());
                }
                mAnimating = true;
                mRv.smoothScrollBy(0, dy, LINEAR, duration);
            };
            mRv.post(mStartScroll);
        });
    }

    /** Releasing the index clears selection but must not abort a quick tap's pending route. */
    public void onFastScrollCompleted() {
        mReleased = true;
        clearSelection();
        if (!mAnimating && mStartScroll == null && (mRequestedLayoutManager == null
                || !mRequestedLayoutManager.hasPendingSectionScrollRequest())) {
            mTargetFastScrollPosition = RecyclerView.NO_POSITION;
        }
    }

    /** Invalidates posted/layout work before stopping ViewFlinger (which dispatches IDLE). */
    void cancel(boolean stopScroll) {
        boolean ownedScroll = mAnimating;
        if (BuildConfig.DEBUG && mTargetFastScrollPosition != RecyclerView.NO_POSITION) {
            Log.d(TAG, "cancel generation=" + mGeneration
                    + " target=" + mTargetFastScrollPosition + " stop=" + stopScroll
                    + " consumedDy=" + mConsumedDistance);
        }
        mGeneration++;
        mRv.cancelPendingAlphabetBoundaryScroll();
        mAnimating = false;
        mTargetFastScrollPosition = RecyclerView.NO_POSITION;
        if (mStartScroll != null) {
            mRv.removeCallbacks(mStartScroll);
            mStartScroll = null;
        }
        if (mRequestedLayoutManager != null) {
            mRequestedLayoutManager.cancelSectionScrollRequest();
            mRequestedLayoutManager = null;
        }
        clearSelection();
        if (stopScroll && ownedScroll) mRv.stopScroll();
    }

    private void finishSelection() {
        // Keep the pixel anchor stable through any relayout posted by the final frame.
        // A new route, touch drag, adapter change or detach explicitly cancels this mode.
        clearSelection();
        if (mReleased) {
            mTargetFastScrollPosition = RecyclerView.NO_POSITION;
        } else if (mTargetFastScrollPosition != RecyclerView.NO_POSITION) {
            mLastSelectedViewHolder =
                    mRv.findViewHolderForAdapterPosition(mTargetFastScrollPosition);
            if (mLastSelectedViewHolder != null) {
                mLastSelectedViewHolder.itemView.setActivated(true);
                mLastSelectedViewHolder.setIsRecyclable(false);
            }
        }
    }

    void onChildDetached(View child) {
        if (mLastSelectedViewHolder != null && mLastSelectedViewHolder.itemView == child) {
            clearSelection();
        }
    }

    private void clearSelection() {
        if (mLastSelectedViewHolder != null) {
            mLastSelectedViewHolder.itemView.setActivated(false);
            mLastSelectedViewHolder.setIsRecyclable(true);
            mLastSelectedViewHolder = null;
        }
    }
}
