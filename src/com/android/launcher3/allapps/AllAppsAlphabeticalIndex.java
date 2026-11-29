/*
 * Copyright (C) 2026
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
 */
package com.android.launcher3.allapps;

import android.icu.text.AlphabeticIndex;

import com.android.launcher3.model.data.AppInfo;

import java.text.Collator;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/** Locale-independent sorting and sections for the all-apps drawer only. */
final class AllAppsAlphabeticalIndex implements Comparator<AppInfo> {
    private final AlphabeticIndex.ImmutableIndex<Object> mIndex =
            new AlphabeticIndex<Object>(Locale.SIMPLIFIED_CHINESE)
                    .addLabels(Locale.ENGLISH).buildImmutableIndex();
    private final Collator mCollator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
    private final Map<AppInfo, String> mSections = new IdentityHashMap<>();

    String section(AppInfo app) {
        String section = mSections.get(app);
        if (section == null) {
            String title = app.title == null ? "" : app.title.toString().trim();
            if (title.isEmpty() || !Character.isLetter(title.codePointAt(0))) {
                section = "#";
            } else {
                section = mIndex.getBucket(mIndex.getBucketIndex(title)).getLabel()
                        .toUpperCase(Locale.ROOT);
                if (section.length() != 1 || section.charAt(0) < 'A' || section.charAt(0) > 'Z') {
                    section = "#";
                }
            }
            mSections.put(app, section);
        }
        return section;
    }

    @Override
    public int compare(AppInfo a, AppInfo b) {
        String sectionA = section(a);
        String sectionB = section(b);
        if (!sectionA.equals(sectionB)) {
            if (sectionA.equals("#")) return -1;
            if (sectionB.equals("#")) return 1;
            return sectionA.compareTo(sectionB);
        }
        String titleA = a.title == null ? "" : a.title.toString().trim();
        String titleB = b.title == null ? "" : b.title.toString().trim();
        return mCollator.compare(titleA, titleB);
    }
}
