package com.velos.iosdarklauncher;

import android.content.ComponentName;

public class AppEntry {
    public final String label;
    public final String packageName;
    public final String activityName;
    public final int androidCategory;
    public final String libraryCategory;
    public final ComponentName component;

    public AppEntry(String label, String packageName, String activityName, int androidCategory) {
        this.label = label;
        this.packageName = packageName;
        this.activityName = activityName;
        this.androidCategory = androidCategory;
        this.libraryCategory = CategoryClassifier.classify(label, packageName, androidCategory);
        this.component = new ComponentName(packageName, activityName);
    }
}
