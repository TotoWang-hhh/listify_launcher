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
package com.android.launcher3.util;

import android.content.Context;
import android.graphics.Rect;
import android.util.Log;
import android.util.SparseArray;
import android.util.SparseIntArray;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Px;
import androidx.core.util.Consumer;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.RecyclerView.Adapter;
import androidx.recyclerview.widget.RecyclerView.State;
import androidx.recyclerview.widget.RecyclerView.ViewHolder;

import com.android.launcher3.BuildConfig;

/**
 * Extension of {@link GridLayoutManager} with support for smooth scrolling
 */
public class ScrollableLayoutManager extends GridLayoutManager {

    public static final float PREDICTIVE_BACK_MIN_SCALE = 0.9f;
    public static final float EXTRA_BOTTOM_SPACE_BY_HEIGHT_PERCENT =
            (1 - PREDICTIVE_BACK_MIN_SCALE) / 2;

    // keyed on item type
    protected final SparseIntArray mCachedSizes = new SparseIntArray();

    private RecyclerView mRv;

    /**
     * Precalculated total height keyed on the item position. This is always incremental.
     * Subclass can override {@link #incrementTotalHeight} to incorporate the layout logic.
     * For example all-apps should have same values for items in same row,
     *     sample values: 0, 10, 10, 10, 10, 20, 20, 20, 20
     * whereas widgets will have strictly increasing values
     *     sample values: 0, 10, 50, 60, 110
     */
    private int[] mTotalHeightCache = new int[1];
    private int mLastValidHeightIndex = 0;

    public ScrollableLayoutManager(Context context) {
        super(context, 1, GridLayoutManager.VERTICAL, false);
    }

    @Override
    public void setSpanCount(int spanCount) {
        if (spanCount != getSpanCount() && mRv != null) {
            mRv.stopScroll();
        }
        super.setSpanCount(spanCount);
        invalidateScrollCache();
    }

    @Override
    public void scrollToPositionWithOffset(int position, int offset) {
        if (mRv != null) mRv.stopScroll();
        super.scrollToPositionWithOffset(position, offset);
    }

    @Override
    public void onAttachedToWindow(RecyclerView view) {
        super.onAttachedToWindow(view);
        mRv = view;
    }

    @Override
    public void onDetachedFromWindow(RecyclerView view, RecyclerView.Recycler recycler) {
        cancelSectionScrollRequest();
        mSectionDistance = null;
        invalidateScrollCache();
        super.onDetachedFromWindow(view, recycler);
        mRv = null;
    }

    @Override
    public void layoutDecorated(@NonNull View child, int left, int top, int right, int bottom) {
        super.layoutDecorated(child, left, top, right, bottom);
        updateCachedSize(child);
    }

    @Override
    public void layoutDecoratedWithMargins(@NonNull View child, int left, int top, int right,
            int bottom) {
        super.layoutDecoratedWithMargins(child, left, top, right, bottom);
        updateCachedSize(child);
    }

    private void updateCachedSize(@NonNull View child) {
        int viewType = mRv.getChildViewHolder(child).getItemViewType();
        int size = child.getMeasuredHeight();
        if (mCachedSizes.get(viewType, -1) != size) {
            invalidateScrollCache();
        }
        mCachedSizes.put(viewType, size);
    }

    @Override
    public int computeVerticalScrollExtent(State state) {
        return mRv == null ? 0 : mRv.getHeight();
    }

    @Override
    public int computeVerticalScrollOffset(State state) {
        Adapter adapter = mRv == null ? null : mRv.getAdapter();
        if (adapter == null) {
            return 0;
        }
        if (adapter.getItemCount() == 0 || getChildCount() == 0) {
            return 0;
        }
        View child = getChildAt(0);
        ViewHolder holder = mRv.findContainingViewHolder(child);
        if (holder == null) {
            return 0;
        }
        int itemPosition = holder.getLayoutPosition();
        if (itemPosition < 0) {
            return 0;
        }
        return getPaddingTop() + getItemsHeight(adapter, itemPosition) - getDecoratedTop(child);
    }

    @Override
    public int computeVerticalScrollRange(State state) {
        Adapter adapter = mRv == null ? null : mRv.getAdapter();
        return adapter == null ? 0 : getItemsHeight(adapter, adapter.getItemCount());
    }

    /**
     * Measures a section route during a real layout, where the Recycler can safely supply and
     * recycle off-screen views. This deliberately does not use the scrollbar's estimated,
     * view-type-based height cache: headers can have different heights even within one type.
     */
    public void requestSectionScrollDistance(int position, boolean snapToStart,
            Consumer<Integer> callback) {
        if (mRv != null && mRv.isLayoutRequested()) {
            mSectionTops = null;
            mSectionBottoms = null;
        }
        mSectionNavigationActive = true;
        mSectionPosition = position;
        mSectionSnapToStart = snapToStart;
        mSectionDistanceCallback = callback;
        if (mRv != null && !mRv.hasPendingAdapterUpdates() && !mRv.isLayoutRequested()
                && !mRv.isComputingLayout() && position >= 0 && position < getItemCount()
                && getChildCount() > 0 && hasSectionGeometry(getItemCount())) {
            mSectionDistanceCallback = null;
            callback.accept(getSectionScrollDistance());
        } else {
            requestLayout();
        }
    }

    public boolean hasPendingSectionScrollRequest() {
        return mSectionDistanceCallback != null;
    }

    public void cancelSectionScrollRequest() {
        mSectionDistanceCallback = null;
        mSectionNavigationActive = false;
    }

    private boolean mSectionNavigationActive;
    private int mSectionPosition;
    private boolean mSectionSnapToStart;
    private Consumer<Integer> mSectionDistanceCallback;
    private Integer mSectionDistance;
    // Exact row geometry is reused while the adapter and measurement constraints are unchanged.
    // Retargeting then needs only the current attached anchor, not another layout/measure pass.
    private int[] mSectionTops;
    private int[] mSectionBottoms;
    private int mSectionTotalHeight;
    private int mSectionWidthSpec;
    private int mSectionHeightSpec;
    private int mSectionSpanCount;
    private boolean mSectionRtl;

    @Override
    public void onLayoutChildren(RecyclerView.Recycler recycler, State state) {
        if (!state.isPreLayout() && mSectionDistanceCallback == null) {
            // A content-driven requestLayout need not carry an adapter notification.
            mSectionTops = null;
            mSectionBottoms = null;
        }
        View previousAnchor = getChildCount() == 0 ? null : getChildAt(0);
        int previousPosition = previousAnchor == null ? -1 : getPosition(previousAnchor);
        int previousTop = previousAnchor == null ? 0 : getDecoratedTop(previousAnchor);
        boolean sectionLayout = mSectionNavigationActive;
        if (sectionLayout && !state.isPreLayout() && previousAnchor != null
                && previousPosition >= 0 && previousPosition < state.getItemCount()
                && mRv != null && !mRv.hasPendingAdapterUpdates()) {
            // A measurement-only relayout must not choose a different visible row as anchor.
            // Preserve even a partially/off-screen extra-layout row at its exact old offset.
            RecyclerView.LayoutParams lp =
                    (RecyclerView.LayoutParams) previousAnchor.getLayoutParams();
            super.scrollToPositionWithOffset(previousPosition,
                    previousTop - lp.topMargin - getPaddingTop());
        }
        super.onLayoutChildren(recycler, state);
        if (BuildConfig.DEBUG && sectionLayout && !state.isPreLayout()) {
            View sameAnchor = findViewByPosition(previousPosition);
            Log.d("AllAppsSectionScroll", "layout target=" + mSectionPosition
                    + " anchor=" + previousPosition + " beforeTop=" + previousTop
                    + " afterTop=" + (sameAnchor == null ? "detached"
                            : Integer.toString(getDecoratedTop(sameAnchor)))
                    + " paddingTop=" + getPaddingTop());
        }
        mSectionDistance = null;
        if (!state.isPreLayout() && mSectionDistanceCallback != null
                && mSectionPosition >= 0 && mSectionPosition < state.getItemCount()
                && getChildCount() > 0) {
            if (!hasSectionGeometry(state.getItemCount())) {
                measureSectionGeometry(recycler, state.getItemCount());
            }
            mSectionDistance = getSectionScrollDistance();
        }
    }

    @Override
    public void onLayoutCompleted(State state) {
        super.onLayoutCompleted(state);
        if (!state.isPreLayout() && mSectionDistance != null
                && mSectionDistanceCallback != null) {
            Consumer<Integer> callback = mSectionDistanceCallback;
            mSectionDistanceCallback = null;
            callback.accept(mSectionDistance);
        }
    }

    /** Only types whose bound content never changes their measured height may opt in. */
    protected boolean isSectionHeightUniform(int viewType) {
        return false;
    }

    /** Fixed-height layouts with binding side effects can be measured without binding. */
    protected boolean isSectionMeasurementBindingRequired(int viewType) {
        return true;
    }

    private int getSectionWidthSpec() {
        return View.MeasureSpec.makeMeasureSpec(
                getWidth() - getPaddingLeft() - getPaddingRight(), getWidthMode());
    }

    private int getSectionHeightSpec() {
        return View.MeasureSpec.makeMeasureSpec(
                getHeight() - getPaddingTop() - getPaddingBottom(), getHeightMode());
    }

    private boolean hasSectionGeometry(int count) {
        return mSectionTops != null && mSectionTops.length == count
                && mSectionWidthSpec == getSectionWidthSpec()
                && mSectionHeightSpec == getSectionHeightSpec()
                && mSectionSpanCount == getSpanCount() && mSectionRtl == isLayoutRTL();
    }

    private void measureSectionGeometry(RecyclerView.Recycler recycler, int count) {
        Adapter<?> adapter = mRv == null ? null : mRv.getAdapter();
        if (adapter == null) return;
        int[] tops = new int[count];
        int[] bottoms = new int[count];
        int spanCount = getSpanCount();
        int space = getWidth() - getPaddingLeft() - getPaddingRight();
        // Match GridLayoutManager's distribution of rounding pixels across spans.
        int[] borders = new int[spanCount + 1];
        int remainder = 0;
        for (int i = 1; i <= spanCount; i++) {
            int size = space / spanCount;
            remainder += space % spanCount;
            if (remainder > 0 && spanCount - remainder < space % spanCount) {
                size++;
                remainder -= spanCount;
            }
            borders[i] = borders[i - 1] + size;
        }
        SparseArray<SparseIntArray> uniformHeights = new SparseArray<>();
        int totalHeight = 0;
        int rowStart = 0;
        int rowHeight = 0;
        int usedSpans = 0;
        for (int position = 0; position < count; position++) {
            int spans = getSpanSizeLookup().getSpanSize(position);
            if (usedSpans + spans > spanCount) {
                for (int j = rowStart; j < position; j++) {
                    tops[j] = totalHeight;
                    bottoms[j] = totalHeight + rowHeight;
                }
                totalHeight += rowHeight;
                rowStart = position;
                rowHeight = 0;
                usedSpans = 0;
            }
            int firstSpan = isLayoutRTL() ? spanCount - usedSpans - spans : usedSpans;
            int width = borders[firstSpan + spans] - borders[firstSpan];
            int type = adapter.getItemViewType(position);
            SparseIntArray heights = uniformHeights.get(type);
            int height = heights == null ? -1 : heights.get(width, -1);
            if (height < 0) {
                // A laid-out grid cell may have been stretched to a taller sibling's height.
                // Measure a fresh fixed-size sample before sharing its height across rows.
                View child = isSectionHeightUniform(type) ? null : findViewByPosition(position);
                boolean attached = child != null;
                ViewHolder unboundHolder = null;
                if (!attached) {
                    if (isSectionMeasurementBindingRequired(type)) {
                        child = recycler.getViewForPosition(position);
                    } else {
                        unboundHolder = adapter.createViewHolder(mRv, type);
                        child = unboundHolder.itemView;
                        // Adapter-created samples are not managed by RecyclerView: their
                        // LayoutParams do not carry RecyclerView's internal ViewHolder link.
                        // Normalize the params but never query item decorations for these samples.
                        android.view.ViewGroup.LayoutParams params = child.getLayoutParams();
                        if (params == null) {
                            child.setLayoutParams(generateDefaultLayoutParams());
                        } else if (!(params instanceof GridLayoutManager.LayoutParams)) {
                            child.setLayoutParams(generateLayoutParams(params));
                        }
                    }
                }
                try {
                    RecyclerView.LayoutParams lp =
                            (RecyclerView.LayoutParams) child.getLayoutParams();
                    if (!attached) {
                        Rect insets = new Rect();
                        // Unbound fixed-height samples have no adapter position / holder.
                        // Current AllApps decorations only draw and add no item offsets.
                        // Bound recycler views still use the standard decoration calculation.
                        if (unboundHolder == null) {
                            calculateItemDecorationsForChild(child, insets);
                        }
                        int horizontalInsets = insets.left + insets.right
                                + lp.leftMargin + lp.rightMargin;
                        int verticalInsets = insets.top + insets.bottom
                                + lp.topMargin + lp.bottomMargin;
                        child.measure(getChildMeasureSpec(width, getWidthMode(),
                                        horizontalInsets, lp.width, false),
                                getChildMeasureSpec(getHeight() - getPaddingTop()
                                                - getPaddingBottom(), getHeightMode(),
                                        verticalInsets, lp.height, true));
                    }
                    height = (unboundHolder == null
                            ? getDecoratedMeasuredHeight(child) : child.getMeasuredHeight())
                            + lp.topMargin + lp.bottomMargin;
                } finally {
                    if (unboundHolder != null) {
                        mRv.getRecycledViewPool().putRecycledView(unboundHolder);
                    } else if (!attached) {
                        // Recycler.recycleView also unscraps/removes temporary detached views.
                        // Do not attach measurement views or dispatch child-attached callbacks.
                        recycler.recycleView(child);
                    }
                }
                if (isSectionHeightUniform(type)) {
                    if (heights == null) {
                        heights = new SparseIntArray();
                        uniformHeights.put(type, heights);
                    }
                    heights.put(width, height);
                }
            }
            rowHeight = Math.max(rowHeight, height);
            usedSpans += spans;
        }
        for (int j = rowStart; j < count; j++) {
            tops[j] = totalHeight;
            bottoms[j] = totalHeight + rowHeight;
        }
        totalHeight += rowHeight;
        mSectionTops = tops;
        mSectionBottoms = bottoms;
        mSectionTotalHeight = totalHeight;
        mSectionWidthSpec = getSectionWidthSpec();
        mSectionHeightSpec = getSectionHeightSpec();
        mSectionSpanCount = spanCount;
        mSectionRtl = isLayoutRTL();
    }

    /** Revalidate immediately before starting animation; null means another layout is needed. */
    public Integer recheckSectionScrollDistance(int position) {
        if (mRv == null || mRv.hasPendingAdapterUpdates() || mRv.isLayoutRequested()
                || mRv.isComputingLayout() || position != mSectionPosition
                || position < 0 || position >= getItemCount()
                || !hasSectionGeometry(getItemCount()) || getChildCount() == 0) {
            return null;
        }
        return getSectionScrollDistance();
    }

    /** Additional alignment inset relative to the RecyclerView's existing top padding. */
    protected int getSectionScrollTopOffset() {
        return 0;
    }

    private int getSectionScrollDistance() {
        if (mSectionTops == null || mSectionBottoms == null) return 0;
        View anchor = getChildAt(0);
        if (anchor == null) return 0;
        int anchorPosition = getPosition(anchor);
        if (anchorPosition < 0 || anchorPosition >= mSectionTops.length) return 0;
        RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) anchor.getLayoutParams();
        int current = mSectionTops[anchorPosition] - getDecoratedTop(anchor) + lp.topMargin
                + getPaddingTop();
        int viewport = getHeight() - getPaddingTop() - getPaddingBottom();
        int target = mSectionTops[mSectionPosition];
        int inset = getSectionScrollTopOffset();
        if (mSectionSnapToStart) {
            target -= inset;
            // An attached target is authoritative: it may have moved since the layout callback.
            View targetView = findViewByPosition(mSectionPosition);
            if (targetView != null) {
                RecyclerView.LayoutParams targetLp =
                        (RecyclerView.LayoutParams) targetView.getLayoutParams();
                target = current + getDecoratedTop(targetView) - targetLp.topMargin
                        - getPaddingTop() - inset;
            }
        } else if (target >= current) {
            target = mSectionBottoms[mSectionPosition] > current + viewport
                    ? mSectionBottoms[mSectionPosition] - viewport : current;
        }
        target = Math.max(0, Math.min(target, Math.max(0, mSectionTotalHeight - viewport)));
        return target - current;
    }

    @Override
    protected void calculateExtraLayoutSpace(RecyclerView.State state, int[] extraLayoutSpace) {
        super.calculateExtraLayoutSpace(state, extraLayoutSpace);
        @Px int extraSpacePx = (int) (getHeight() * EXTRA_BOTTOM_SPACE_BY_HEIGHT_PERCENT);
        extraLayoutSpace[1] = Math.max(extraLayoutSpace[1], extraSpacePx);
    }

    /**
     * Returns the sum of the height, in pixels, of this list adapter's items from index
     * 0 (inclusive) until {@code untilIndex} (exclusive). If untilIndex is same as the itemCount,
     * it returns the full height of all the items.
     *
     * <p>If the untilIndex is larger than the total number of items in this adapter, returns the
     * sum of all items' height.
     */
    private int getItemsHeight(Adapter adapter, int untilIndex) {
        final int totalItems = adapter.getItemCount();
        if (mTotalHeightCache.length < (totalItems + 1)) {
            mTotalHeightCache = new int[totalItems + 1];
            mLastValidHeightIndex = 0;
        }
        if (untilIndex > totalItems) {
            untilIndex = totalItems;
        } else if (untilIndex < 0) {
            untilIndex = 0;
        }
        if (untilIndex <= mLastValidHeightIndex) {
            return mTotalHeightCache[untilIndex];
        }

        int totalItemsHeight = mTotalHeightCache[mLastValidHeightIndex];
        for (int i = mLastValidHeightIndex; i < untilIndex; i++) {
            totalItemsHeight = incrementTotalHeight(adapter, i, totalItemsHeight);
            mTotalHeightCache[i + 1] = totalItemsHeight;
        }
        mLastValidHeightIndex = untilIndex;
        return totalItemsHeight;
    }

    /**
     * The current implementation assumes a linear list with every item taking up the whole row.
     * Subclasses should override this method to account for any spanning logic
     */
    protected int incrementTotalHeight(Adapter adapter, int position, int heightUntilLastPos) {
        return heightUntilLastPos + mCachedSizes.get(adapter.getItemViewType(position));
    }

    private void invalidateScrollCache() {
        mLastValidHeightIndex = 0;
        mSectionTops = null;
        mSectionBottoms = null;
    }

    @Override
    public void onAdapterChanged(Adapter oldAdapter, Adapter newAdapter) {
        super.onAdapterChanged(oldAdapter, newAdapter);
        mCachedSizes.clear();
        invalidateScrollCache();
    }

    @Override
    public void onItemsAdded(RecyclerView recyclerView, int positionStart, int itemCount) {
        super.onItemsAdded(recyclerView, positionStart, itemCount);
        invalidateScrollCache();
    }

    @Override
    public void onItemsChanged(RecyclerView recyclerView) {
        super.onItemsChanged(recyclerView);
        invalidateScrollCache();
    }

    @Override
    public void onItemsRemoved(RecyclerView recyclerView, int positionStart, int itemCount) {
        super.onItemsRemoved(recyclerView, positionStart, itemCount);
        invalidateScrollCache();
    }

    @Override
    public void onItemsMoved(RecyclerView recyclerView, int from, int to, int itemCount) {
        super.onItemsMoved(recyclerView, from, to, itemCount);
        invalidateScrollCache();
    }

    @Override
    public void onItemsUpdated(RecyclerView recyclerView, int positionStart, int itemCount,
            Object payload) {
        super.onItemsUpdated(recyclerView, positionStart, itemCount, payload);
        invalidateScrollCache();
    }
}
