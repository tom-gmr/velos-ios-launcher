package com.velos.iosdarklauncher;

import android.content.pm.ApplicationInfo;
import java.util.Locale;

public class CategoryClassifier {
    public static final String CAT_SOCIAL = "Social";
    public static final String CAT_STUDY = "Study & Work";
    public static final String CAT_MEDIA = "Media";
    public static final String CAT_UTILITIES = "Utilities";
    public static final String CAT_GAMES = "Games";
    public static final String CAT_OTHER = "Other";

    public static final String[] ORDERED = new String[]{
        CAT_SOCIAL, CAT_STUDY, CAT_MEDIA, CAT_UTILITIES, CAT_GAMES, CAT_OTHER
    };

    public static String classify(String label, String pkg, int androidCategory) {
        String p = pkg == null ? "" : pkg.toLowerCase(Locale.US);
        String l = label == null ? "" : label.toLowerCase(Locale.US);
        String s = p + " " + l;

        if (androidCategory == ApplicationInfo.CATEGORY_GAME
                || containsAny(s, "game", "pubg", "bgmi", "freefire", "minecraft", "roblox", "chess", "candy", "clash", "brawl", "genshin", "subway", "codm")) {
            return CAT_GAMES;
        }
        if (androidCategory == ApplicationInfo.CATEGORY_SOCIAL
                || containsAny(s, "whatsapp", "instagram", "telegram", "snapchat", "twitter", "x.", "discord", "facebook", "messenger", "reddit", "linkedin", "threads", "signal", "sms", "messages", "mms")) {
            return CAT_SOCIAL;
        }
        if (androidCategory == ApplicationInfo.CATEGORY_PRODUCTIVITY
                || androidCategory == ApplicationInfo.CATEGORY_NEWS
                || containsAny(s, "gmail", "mail", "docs", "sheets", "slides", "drive", "notion", "obsidian", "calendar", "notes", "keep", "cadence", "classroom", "meet", "zoom", "teams", "slack", "pdf", "office", "word", "excel", "chrome", "brave", "firefox", "edge", "safari", "browser", "maps", "translate", "github", "termux", "udemy", "coursera", "duolingo")) {
            return CAT_STUDY;
        }
        if (androidCategory == ApplicationInfo.CATEGORY_AUDIO
                || androidCategory == ApplicationInfo.CATEGORY_VIDEO
                || androidCategory == ApplicationInfo.CATEGORY_IMAGE
                || containsAny(s, "youtube", "spotify", "netflix", "prime", "hotstar", "jio", "music", "podcast", "gallery", "photos", "camera", "vlc", "mxplayer", "capcut", "snapseed", "lightroom", "canva", "twitch", "audible")) {
            return CAT_MEDIA;
        }
        if (containsAny(s, "settings", "clock", "alarm", "calculator", "files", "filemanager", "dialer", "phone", "contacts", "vending", "play store", "pay", "gpay", "phonepe", "paytm", "upi", "bank", "wallet", "recorder", "compass", "weather", "velos", "health", "fitness", "download", "authenticator", "bitwarden")) {
            return CAT_UTILITIES;
        }
        return CAT_OTHER;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }
}
