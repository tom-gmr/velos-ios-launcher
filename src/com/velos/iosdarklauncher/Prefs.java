package com.velos.iosdarklauncher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Prefs {
    public static final String MODE_DARK = "dark";
    public static final String MODE_TINTED = "tinted";
    public static final String MODE_OLED = "oled";

    public static final String WALL_OLED = "oled";
    public static final String WALL_MIDNIGHT = "midnight";
    public static final String WALL_CHARCOAL = "charcoal";
    public static final String WALL_FOREST = "forest";

    public static final String CLOCK_IOS = "ios";
    public static final String CLOCK_THIN = "thin";
    public static final String CLOCK_BOLD = "bold";

    private static final String NAME = "velos_prefs";
    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        this.sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public String getIconMode() {
        return sp.getString("icon_mode", MODE_DARK);
    }

    public void setIconMode(String mode) {
        sp.edit().putString("icon_mode", mode).apply();
    }

    public int getTintColor() {
        return sp.getInt("tint_color", 0xFF60A5FA); // Default iOS ice-blue tint
    }

    public void setTintColor(int color) {
        sp.edit().putInt("tint_color", color).apply();
    }

    public String getWallpaper() {
        return sp.getString("wallpaper", WALL_OLED);
    }

    public void setWallpaper(String w) {
        sp.edit().putString("wallpaper", w).apply();
    }

    public String getClockStyle() {
        return sp.getString("clock_style", CLOCK_IOS);
    }

    public void setClockStyle(String s) {
        sp.edit().putString("clock_style", s).apply();
    }

    public boolean isShowLabels() {
        return sp.getBoolean("show_labels", true);
    }

    public void setShowLabels(boolean show) {
        sp.edit().putBoolean("show_labels", show).apply();
    }

    public List<String> getDockPackages() {
        String raw = sp.getString("dock_pkgs", "");
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split(",")));
    }

    public void setDockPackages(List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pkgs.size() && i < 4; i++) {
            if (i > 0) sb.append(",");
            sb.append(pkgs.get(i));
        }
        sp.edit().putString("dock_pkgs", sb.toString()).apply();
    }

    public Set<String> getHiddenPackages() {
        return new HashSet<>(sp.getStringSet("hidden_pkgs", new HashSet<>()));
    }

    public void toggleHidden(String pkg) {
        Set<String> set = getHiddenPackages();
        if (set.contains(pkg)) set.remove(pkg);
        else set.add(pkg);
        sp.edit().putStringSet("hidden_pkgs", set).apply();
    }
}
