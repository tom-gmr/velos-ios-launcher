package com.velos.iosdarklauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int[] TINT_SWATCHES = new int[]{
        0xFFE5E7EB, // Silver
        0xFF60A5FA, // Ice Blue
        0xFF34D399, // Emerald
        0xFFFBBF24, // Amber
        0xFFFF6B4A, // Coral
        0xFFFB7185  // Rose
    };

    private Prefs prefs;
    private IconEngine iconEngine;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private List<AppEntry> allApps = new ArrayList<>();

    // Root views
    private FrameLayout rootFrame;
    private LinearLayout homeContainer;
    private FrameLayout libraryOverlay;
    private FrameLayout spotlightOverlay;
    private FrameLayout themeOverlay;

    // Home dynamic views
    private TextView clockTimeText;
    private TextView clockDateText;
    private TextView clockAmPmText;
    private BatteryRingView batteryRing;
    private GridLayout homeGrid;
    private LinearLayout dockRow;

    // Library dynamic views
    private EditText librarySearch;
    private LinearLayout libraryContent;
    private String activeCategoryFilter = null;

    // Spotlight dynamic views
    private EditText spotlightSearch;
    private LinearLayout spotlightResults;

    // Gestures & Insets
    private GestureDetector gestureDetector;
    private int insetTop = 0;
    private int insetBottom = 0;

    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            updateClock();
            uiHandler.postDelayed(this, 15000);
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            if (level >= 0 && scale > 0 && batteryRing != null) {
                batteryRing.setBattery(Math.round((level * 100f) / scale), charging);
            }
        }
    };

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClock();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadAppsAsync();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        iconEngine = new IconEngine(this);

        configureEdgeToEdgeWindow();
        buildUi();
        setupGestures();
        registerReceivers();
        applyWallpaper();
        updateClock();
        reloadAppsAsync();
    }

    private void configureEdgeToEdgeWindow() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        }
    }

    private void buildUi() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Color.BLACK);

        // ===== HOME SCREEN =====
        homeContainer = new LinearLayout(this);
        homeContainer.setOrientation(LinearLayout.VERTICAL);
        homeContainer.setPadding(dp(16), dp(14), dp(16), dp(14));

        // Subtle iOS 18 top control pill row
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(12);

        TextView brandPill = new TextView(this);
        brandPill.setText("iOS 18 Dark");
        brandPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        brandPill.setTextColor(0xFFB5B5C0);
        brandPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        brandPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        brandPill.setBackground(roundRect(0x9916161C, dp(16), 0xFF282832, 1));
        topBar.addView(brandPill);

        View spacer = new View(this);
        topBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView libraryBtn = makeChip("App Library", 0x9916161C, 0xFFF5F5F7, 0xFF2C2C36);
        libraryBtn.setOnClickListener(v -> openLibrary());
        LinearLayout.LayoutParams libBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        libBtnLp.rightMargin = dp(8);
        topBar.addView(libraryBtn, libBtnLp);

        TextView themeBtn = makeChip("Theme", 0x9916161C, 0xFF60A5FA, 0xFF2C2C36);
        themeBtn.setOnClickListener(v -> openThemeSheet());
        topBar.addView(themeBtn);
        homeContainer.addView(topBar, topLp);

        // Widgets Row: Clock + Battery Ring
        LinearLayout widgetRow = new LinearLayout(this);
        widgetRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams wrLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(138));
        wrLp.bottomMargin = dp(20);

        // Clock Widget
        LinearLayout clockCard = new LinearLayout(this);
        clockCard.setOrientation(LinearLayout.VERTICAL);
        clockCard.setGravity(Gravity.CENTER_VERTICAL);
        clockCard.setPadding(dp(18), dp(14), dp(14), dp(14));
        clockCard.setBackground(roundRect(0xCC131318, dp(26), 0xFF2A2A34, 1));
        clockCard.setOnClickListener(v -> openClockApp());
        clockCard.setOnLongClickListener(v -> { openThemeSheet(); return true; });

        LinearLayout timeLine = new LinearLayout(this);
        timeLine.setOrientation(LinearLayout.HORIZONTAL);
        timeLine.setGravity(Gravity.BOTTOM);

        clockTimeText = new TextView(this);
        clockTimeText.setText("10:24");
        clockTimeText.setTextColor(0xFFF5F5F7);
        clockTimeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
        clockTimeText.setIncludeFontPadding(false);
        clockTimeText.setFontFeatureSettings("tnum");
        timeLine.addView(clockTimeText);

        clockAmPmText = new TextView(this);
        clockAmPmText.setText("AM");
        clockAmPmText.setTextColor(0xFF8E8E98);
        clockAmPmText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        clockAmPmText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        LinearLayout.LayoutParams amLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        amLp.leftMargin = dp(5);
        amLp.bottomMargin = dp(6);
        timeLine.addView(clockAmPmText, amLp);
        clockCard.addView(timeLine);

        clockDateText = new TextView(this);
        clockDateText.setText("Sat, Dec 26");
        clockDateText.setTextColor(0xFF9898A4);
        clockDateText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        clockDateText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams dtLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtLp.topMargin = dp(6);
        clockCard.addView(clockDateText, dtLp);

        LinearLayout.LayoutParams cCardLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.38f);
        cCardLp.rightMargin = dp(10);
        widgetRow.addView(clockCard, cCardLp);

        // Battery Widget
        FrameLayout battCard = new FrameLayout(this);
        battCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        battCard.setBackground(roundRect(0xCC131318, dp(26), 0xFF2A2A34, 1));
        battCard.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); }
            catch (Throwable ignored) {}
        });
        batteryRing = new BatteryRingView(this);
        battCard.addView(batteryRing, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        widgetRow.addView(battCard, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        homeContainer.addView(widgetRow, wrLp);

        // 4-Column Home Grid (Scrollable if small screen)
        ScrollView homeScroll = new ScrollView(this);
        homeScroll.setVerticalScrollBarEnabled(false);
        homeScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        homeScroll.setOnTouchListener((v, ev) -> gestureDetector.onTouchEvent(ev));

        homeGrid = new GridLayout(this);
        homeGrid.setColumnCount(4);
        homeGrid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        homeScroll.addView(homeGrid, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        homeContainer.addView(homeScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Floating iOS Spotlight Search Pill
        LinearLayout searchPillWrap = new LinearLayout(this);
        searchPillWrap.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams spwLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spwLp.topMargin = dp(10);
        spwLp.bottomMargin = dp(14);

        TextView searchPill = new TextView(this);
        searchPill.setText("Search");
        searchPill.setTextColor(0xFFD1D1DA);
        searchPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        searchPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        searchPill.setGravity(Gravity.CENTER);
        searchPill.setPadding(dp(22), dp(8), dp(22), dp(8));
        searchPill.setBackground(roundRect(0xCC1E1E26, dp(20), 0xFF32323D, 1));
        searchPill.setOnClickListener(v -> openSpotlight());
        searchPillWrap.addView(searchPill);
        homeContainer.addView(searchPillWrap, spwLp);

        // Frosted Obsidian iOS Dock
        dockRow = new LinearLayout(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        dockRow.setGravity(Gravity.CENTER);
        dockRow.setPadding(dp(12), dp(12), dp(12), dp(12));
        dockRow.setBackground(roundRect(0xD91A1A22, dp(32), 0xFF31313D, 1));
        homeContainer.addView(dockRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(88)));

        rootFrame.addView(homeContainer, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Build overlays
        buildLibraryOverlay();
        buildSpotlightOverlay();
        buildThemeOverlay();

        // Apply system bar insets cleanly on all Android versions
        rootFrame.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                insetTop = sys.top;
                insetBottom = sys.bottom;
            } else {
                insetTop = insets.getSystemWindowInsetTop();
                insetBottom = insets.getSystemWindowInsetBottom();
            }
            applyInsets();
            return insets;
        });

        applyClockStyle();
        setContentView(rootFrame);
    }

    private void applyInsets() {
        homeContainer.setPadding(dp(16), insetTop + dp(10), dp(16), insetBottom + dp(12));
        libraryOverlay.setPadding(dp(16), insetTop + dp(12), dp(16), insetBottom + dp(12));
        spotlightOverlay.setPadding(dp(16), insetTop + dp(14), dp(16), insetBottom + dp(14));
        themeOverlay.setPadding(dp(14), insetTop + dp(14), dp(14), insetBottom + dp(14));
    }

    private void buildLibraryOverlay() {
        libraryOverlay = new FrameLayout(this);
        libraryOverlay.setBackgroundColor(0xF5050508);
        libraryOverlay.setVisibility(View.GONE);
        libraryOverlay.setClickable(true);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);

        // Header + search bar
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("App Library");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = makeChip("Home", 0xFF1B1B24, 0xFFF5F5F7, 0xFF2E2E3A);
        closeBtn.setOnClickListener(v -> {
            if (activeCategoryFilter != null) {
                activeCategoryFilter = null;
                renderLibrary();
            } else {
                closeOverlay(libraryOverlay);
            }
        });
        head.addView(closeBtn);
        inner.addView(head);

        librarySearch = makeSearchInput("App Library");
        LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lsLp.topMargin = dp(12);
        lsLp.bottomMargin = dp(14);
        librarySearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderLibrary(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        inner.addView(librarySearch, lsLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        libraryContent = new LinearLayout(this);
        libraryContent.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(libraryContent, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        inner.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        libraryOverlay.addView(inner, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rootFrame.addView(libraryOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildSpotlightOverlay() {
        spotlightOverlay = new FrameLayout(this);
        spotlightOverlay.setBackgroundColor(0xF506060A);
        spotlightOverlay.setVisibility(View.GONE);
        spotlightOverlay.setClickable(true);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        spotlightSearch = makeSearchInput("Search apps, settings or web...");
        spotlightSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderSpotlight(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        ssLp.rightMargin = dp(10);
        row.addView(spotlightSearch, ssLp);

        TextView cancelBtn = new TextView(this);
        cancelBtn.setText("Cancel");
        cancelBtn.setTextColor(0xFF60A5FA);
        cancelBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        cancelBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cancelBtn.setPadding(dp(4), dp(8), dp(4), dp(8));
        cancelBtn.setOnClickListener(v -> closeSpotlight());
        row.addView(cancelBtn);
        inner.addView(row);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scLp.topMargin = dp(16);

        spotlightResults = new LinearLayout(this);
        spotlightResults.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(spotlightResults);
        inner.addView(scroll, scLp);

        spotlightOverlay.addView(inner, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rootFrame.addView(spotlightOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildThemeOverlay() {
        themeOverlay = new FrameLayout(this);
        themeOverlay.setBackgroundColor(0xCC000000);
        themeOverlay.setVisibility(View.GONE);
        themeOverlay.setClickable(true);
        themeOverlay.setOnClickListener(v -> closeOverlay(themeOverlay));

        ScrollView cardScroll = new ScrollView(this);
        FrameLayout.LayoutParams csLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        cardScroll.setBackground(roundRect(0xFF121217, dp(30), 0xFF2D2D38, 1));
        cardScroll.setClickable(true);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(20), dp(20), dp(20), dp(22));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("iOS 18 Dark Studio");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView doneBtn = makeChip("Done", 0xFFFFFFFF, 0xFF09090B, 0xFFFFFFFF);
        doneBtn.setOnClickListener(v -> closeOverlay(themeOverlay));
        header.addView(doneBtn);
        sheet.addView(header);

        // Icon Style Section
        sheet.addView(makeSectionLabel("APP ICON STYLE"));
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.addView(makeChoiceBtn("iOS Dark", () -> {
            prefs.setIconMode(Prefs.MODE_DARK); refreshIconsAndTheme();
        }), weightedLp(1, 6));
        modeRow.addView(makeChoiceBtn("Tinted", () -> {
            prefs.setIconMode(Prefs.MODE_TINTED); refreshIconsAndTheme();
        }), weightedLp(1, 6));
        modeRow.addView(makeChoiceBtn("OLED Pure", () -> {
            prefs.setIconMode(Prefs.MODE_OLED); refreshIconsAndTheme();
        }), weightedLp(1, 0));
        sheet.addView(modeRow);

        // Tint Swatches
        sheet.addView(makeSectionLabel("TINT ACCENT (FOR TINTED & OLED)"));
        LinearLayout swatchRow = new LinearLayout(this);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setGravity(Gravity.CENTER_VERTICAL);
        for (int color : TINT_SWATCHES) {
            View dot = new View(this);
            dot.setBackground(roundRect(color, dp(20), 0x44FFFFFF, 2));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(36), dp(36));
            dlp.rightMargin = dp(12);
            dot.setOnClickListener(v -> {
                prefs.setTintColor(color);
                if (Prefs.MODE_DARK.equals(prefs.getIconMode())) {
                    prefs.setIconMode(Prefs.MODE_TINTED);
                }
                refreshIconsAndTheme();
                Toast.makeText(this, "Icon tint updated", Toast.LENGTH_SHORT).show();
            });
            swatchRow.addView(dot, dlp);
        }
        sheet.addView(swatchRow);

        // Wallpaper Presets
        sheet.addView(makeSectionLabel("DARK WALLPAPER"));
        LinearLayout wallRow = new LinearLayout(this);
        wallRow.setOrientation(LinearLayout.HORIZONTAL);
        wallRow.addView(makeChoiceBtn("OLED", () -> { prefs.setWallpaper(Prefs.WALL_OLED); applyWallpaper(); }), weightedLp(1, 6));
        wallRow.addView(makeChoiceBtn("Midnight", () -> { prefs.setWallpaper(Prefs.WALL_MIDNIGHT); applyWallpaper(); }), weightedLp(1, 6));
        wallRow.addView(makeChoiceBtn("Charcoal", () -> { prefs.setWallpaper(Prefs.WALL_CHARCOAL); applyWallpaper(); }), weightedLp(1, 6));
        wallRow.addView(makeChoiceBtn("Forest", () -> { prefs.setWallpaper(Prefs.WALL_FOREST); applyWallpaper(); }), weightedLp(1, 0));
        sheet.addView(wallRow);

        // Clock Style
        sheet.addView(makeSectionLabel("HOME CLOCK STYLE"));
        LinearLayout clkRow = new LinearLayout(this);
        clkRow.setOrientation(LinearLayout.HORIZONTAL);
        clkRow.addView(makeChoiceBtn("iOS", () -> { prefs.setClockStyle(Prefs.CLOCK_IOS); applyClockStyle(); }), weightedLp(1, 6));
        clkRow.addView(makeChoiceBtn("Thin", () -> { prefs.setClockStyle(Prefs.CLOCK_THIN); applyClockStyle(); }), weightedLp(1, 6));
        clkRow.addView(makeChoiceBtn("Bold", () -> { prefs.setClockStyle(Prefs.CLOCK_BOLD); applyClockStyle(); }), weightedLp(1, 0));
        sheet.addView(clkRow);

        // Show Labels toggle
        LinearLayout lblRow = new LinearLayout(this);
        lblRow.setOrientation(LinearLayout.HORIZONTAL);
        lblRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lrLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lrLp.topMargin = dp(16);
        TextView lblText = new TextView(this);
        lblText.setText("Show App Labels (turn off for iOS Large Icons)");
        lblText.setTextColor(0xFFE4E4E7);
        lblText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lblRow.addView(lblText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch lblSwitch = new Switch(this);
        lblSwitch.setChecked(prefs.isShowLabels());
        lblSwitch.setOnCheckedChangeListener((btn, checked) -> {
            prefs.setShowLabels(checked);
            renderHome();
        });
        lblRow.addView(lblSwitch);
        sheet.addView(lblRow, lrLp);

        // Set Default Home Launcher Button
        TextView defaultBtn = new TextView(this);
        defaultBtn.setText("Set as Default Home App");
        defaultBtn.setTextColor(0xFF041A0A);
        defaultBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        defaultBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        defaultBtn.setGravity(Gravity.CENTER);
        defaultBtn.setPadding(dp(16), dp(13), dp(16), dp(13));
        defaultBtn.setBackground(roundRect(0xFF30D158, dp(18), 0xFF30D158, 0));
        defaultBtn.setOnClickListener(v -> openDefaultLauncherSettings());
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dbLp.topMargin = dp(18);
        sheet.addView(defaultBtn, dbLp);

        cardScroll.addView(sheet);
        themeOverlay.addView(cardScroll, csLp);
        rootFrame.addView(themeOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dy = e2.getY() - e1.getY();
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > dp(55)) {
                    if (dy < 0) { openLibrary(); return true; }
                    else { openSpotlight(); return true; }
                } else if (dx < -dp(70) && Math.abs(dx) > Math.abs(dy)) {
                    openLibrary();
                    return true;
                }
                return false;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                openThemeSheet();
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (libraryOverlay.getVisibility() != View.VISIBLE
                && spotlightOverlay.getVisibility() != View.VISIBLE
                && themeOverlay.getVisibility() != View.VISIBLE) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void registerSafe(BroadcastReceiver r, IntentFilter f) {
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(r, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(r, f);
        }
    }

    private void registerReceivers() {
        registerSafe(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        registerSafe(timeReceiver, new IntentFilter(Intent.ACTION_TIME_TICK));
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addDataScheme("package");
        registerSafe(packageReceiver, pkgFilter);
        uiHandler.post(clockTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacks(clockTicker);
        try { unregisterReceiver(batteryReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(packageReceiver); } catch (Throwable ignored) {}
        executor.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (spotlightOverlay.getVisibility() == View.VISIBLE) {
            closeSpotlight();
        } else if (themeOverlay.getVisibility() == View.VISIBLE) {
            closeOverlay(themeOverlay);
        } else if (libraryOverlay.getVisibility() == View.VISIBLE) {
            if (activeCategoryFilter != null) {
                activeCategoryFilter = null;
                renderLibrary();
            } else {
                closeOverlay(libraryOverlay);
            }
        }
        // Stay on home screen when already home
    }

    private void reloadAppsAsync() {
        executor.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
            List<AppEntry> list = new ArrayList<>();
            String myPkg = getPackageName();
            for (ResolveInfo ri : resolved) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(myPkg)) continue;
                String lbl = String.valueOf(ri.loadLabel(pm));
                int cat = ri.activityInfo.applicationInfo.category;
                list.add(new AppEntry(lbl, pkg, ri.activityInfo.name, cat));
            }
            Collections.sort(list, (a, b) -> a.label.compareToIgnoreCase(b.label));

            // Pre-render first 20 icons off the main thread
            String mode = prefs.getIconMode();
            int tint = prefs.getTintColor();
            int sz = dp(60);
            for (int i = 0; i < Math.min(20, list.size()); i++) {
                iconEngine.getIcon(list.get(i), sz, mode, tint);
            }

            uiHandler.post(() -> {
                allApps = list;
                renderHome();
                if (libraryOverlay.getVisibility() == View.VISIBLE) renderLibrary();
                if (spotlightOverlay.getVisibility() == View.VISIBLE) renderSpotlight();
            });
        });
    }

    private void refreshIconsAndTheme() {
        iconEngine.clearCache();
        renderHome();
        if (libraryOverlay.getVisibility() == View.VISIBLE) renderLibrary();
        if (spotlightOverlay.getVisibility() == View.VISIBLE) renderSpotlight();
    }

    private List<AppEntry> resolveDockApps() {
        List<String> saved = prefs.getDockPackages();
        List<AppEntry> dock = new ArrayList<>();
        if (!saved.isEmpty()) {
            for (String p : saved) {
                for (AppEntry a : allApps) {
                    if (a.packageName.equals(p) && !dock.contains(a)) {
                        dock.add(a);
                        break;
                    }
                }
            }
        }
        if (dock.size() < 4) {
            String[] preferred = {"dialer", "phone", "messaging", "mms", "whatsapp", "chrome", "browser", "camera"};
            for (String key : preferred) {
                if (dock.size() >= 4) break;
                for (AppEntry a : allApps) {
                    if (dock.contains(a)) continue;
                    String s = (a.packageName + " " + a.label).toLowerCase(Locale.US);
                    if (s.contains(key)) {
                        dock.add(a);
                        break;
                    }
                }
            }
            for (AppEntry a : allApps) {
                if (dock.size() >= 4) break;
                if (!dock.contains(a)) dock.add(a);
            }
        }
        return dock;
    }

    private void renderHome() {
        List<AppEntry> dockApps = resolveDockApps();
        Set<String> hidden = prefs.getHiddenPackages();
        List<String> dockPkgs = new ArrayList<>();
        for (AppEntry d : dockApps) dockPkgs.add(d.packageName);

        boolean showLabels = prefs.isShowLabels();
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - dp(32)) / 4;
        int iconSize = Math.min(dp(showLabels ? 60 : 66), cellW - dp(18));

        // Populate Home Grid (up to 16 visible apps)
        homeGrid.removeAllViews();
        int count = 0;
        for (AppEntry app : allApps) {
            if (dockPkgs.contains(app.packageName) || hidden.contains(app.packageName)) continue;
            if (count >= 16) break;
            View tile = buildAppTile(app, iconSize, showLabels, cellW, dockPkgs);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cellW;
            glp.bottomMargin = dp(showLabels ? 16 : 18);
            homeGrid.addView(tile, glp);
            count++;
        }

        // Populate Dock
        dockRow.removeAllViews();
        int dockIconSz = dp(58);
        for (AppEntry d : dockApps) {
            View iconTile = buildAppTile(d, dockIconSz, false, 0, dockPkgs);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dockRow.addView(iconTile, dlp);
        }
    }

    private View buildAppTile(AppEntry app, int iconSizePx, boolean showLabel, int fixedWidth, List<String> dockPkgs) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(2), dp(2), dp(2), dp(2));

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap bmp = iconEngine.getIcon(app, iconSizePx, prefs.getIconMode(), prefs.getTintColor());
        iv.setImageBitmap(bmp);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
        box.addView(iv, ilp);

        if (showLabel) {
            TextView tv = new TextView(this);
            tv.setText(app.label);
            tv.setTextColor(0xFFE5E5EC);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tv.setMaxLines(1);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                fixedWidth > 0 ? fixedWidth - dp(8) : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(5);
            box.addView(tv, tlp);
        }

        box.setOnClickListener(v -> {
            v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).withEndAction(() -> {
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                launchApp(app);
            }).start();
        });
        box.setOnLongClickListener(v -> {
            showAppMenu(app, dockPkgs);
            return true;
        });
        return box;
    }

    private void showAppMenu(AppEntry app, List<String> dockPkgs) {
        boolean inDock = dockPkgs.contains(app.packageName);
        boolean isHidden = prefs.getHiddenPackages().contains(app.packageName);
        String[] options = new String[]{
            "Open " + app.label,
            inDock ? "Remove from Dock" : "Pin to Dock",
            isHidden ? "Show on Home Screen" : "Hide from Home Screen",
            "App Info",
            "Switch Icon Theme"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(app.label)
            .setItems(options, (d, which) -> {
                if (which == 0) launchApp(app);
                else if (which == 1) {
                    List<String> next = new ArrayList<>(dockPkgs);
                    if (inDock) next.remove(app.packageName);
                    else {
                        if (next.size() >= 4) next.remove(3);
                        next.add(0, app.packageName);
                    }
                    prefs.setDockPackages(next);
                    renderHome();
                } else if (which == 2) {
                    prefs.toggleHidden(app.packageName);
                    renderHome();
                } else if (which == 3) {
                    Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    info.setData(Uri.parse("package:" + app.packageName));
                    startActivity(info);
                } else if (which == 4) {
                    openThemeSheet();
                }
            })
            .show();
    }

    private void renderLibrary() {
        libraryContent.removeAllViews();
        String query = librarySearch.getText().toString().trim().toLowerCase(Locale.US);

        // Search active OR category opened -> clean A-Z list
        if (!query.isEmpty() || activeCategoryFilter != null) {
            if (activeCategoryFilter != null && query.isEmpty()) {
                TextView catHead = new TextView(this);
                catHead.setText(activeCategoryFilter + "  (tap Home to go back)");
                catHead.setTextColor(0xFF60A5FA);
                catHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                catHead.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                catHead.setPadding(dp(4), 0, dp(4), dp(12));
                libraryContent.addView(catHead);
            }
            for (AppEntry app : allApps) {
                if (activeCategoryFilter != null && !activeCategoryFilter.equals(app.libraryCategory)) continue;
                if (!query.isEmpty() && !app.label.toLowerCase(Locale.US).contains(query)
                        && !app.packageName.toLowerCase(Locale.US).contains(query)) continue;
                libraryContent.addView(buildListRow(app));
            }
            return;
        }

        // Group into iOS 18 App Library Category Folders (2 per row)
        Map<String, List<AppEntry>> grouped = new LinkedHashMap<>();
        for (String cat : CategoryClassifier.ORDERED) grouped.put(cat, new ArrayList<>());
        for (AppEntry app : allApps) {
            List<AppEntry> bucket = grouped.get(app.libraryCategory);
            if (bucket != null) bucket.add(app);
        }

        List<Map.Entry<String, List<AppEntry>>> nonEmpty = new ArrayList<>();
        for (Map.Entry<String, List<AppEntry>> e : grouped.entrySet()) {
            if (!e.getValue().isEmpty()) nonEmpty.add(e);
        }

        for (int i = 0; i < nonEmpty.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(16);

            row.addView(buildFolderCard(nonEmpty.get(i).getKey(), nonEmpty.get(i).getValue()), weightedLp(1, 8));
            if (i + 1 < nonEmpty.size()) {
                row.addView(buildFolderCard(nonEmpty.get(i + 1).getKey(), nonEmpty.get(i + 1).getValue()), weightedLp(1, 0));
            } else {
                row.addView(new View(this), weightedLp(1, 0));
            }
            libraryContent.addView(row, rlp);
        }
    }

    private View buildFolderCard(String category, List<AppEntry> apps) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);

        GridLayout card = new GridLayout(this);
        card.setColumnCount(2);
        card.setRowCount(2);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(roundRect(0xCC16161E, dp(26), 0xFF2B2B36, 1));
        card.setOnClickListener(v -> {
            activeCategoryFilter = category;
            renderLibrary();
        });

        int bigSz = dp(52);
        int cellSz = dp(62);
        for (int i = 0; i < 4; i++) {
            FrameLayout slot = new FrameLayout(this);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cellSz;
            glp.height = cellSz;
            glp.setMargins(dp(3), dp(3), dp(3), dp(3));

            if (i < 3 && i < apps.size()) {
                AppEntry app = apps.get(i);
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(iconEngine.getIcon(app, bigSz, prefs.getIconMode(), prefs.getTintColor()));
                iv.setOnClickListener(v -> launchApp(app));
                slot.addView(iv, new FrameLayout.LayoutParams(bigSz, bigSz, Gravity.CENTER));
            } else if (i == 3 && apps.size() > 3) {
                GridLayout mini = new GridLayout(this);
                mini.setColumnCount(2);
                mini.setRowCount(2);
                int mSz = dp(22);
                for (int j = 3; j < Math.min(7, apps.size()); j++) {
                    ImageView mv = new ImageView(this);
                    mv.setImageBitmap(iconEngine.getIcon(apps.get(j), mSz, prefs.getIconMode(), prefs.getTintColor()));
                    GridLayout.LayoutParams mlp = new GridLayout.LayoutParams();
                    mlp.width = mSz;
                    mlp.height = mSz;
                    mlp.setMargins(dp(2), dp(2), dp(2), dp(2));
                    mini.addView(mv, mlp);
                }
                mini.setOnClickListener(v -> { activeCategoryFilter = category; renderLibrary(); });
                slot.addView(mini, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            }
            card.addView(slot, glp);
        }

        wrap.addView(card, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView label = new TextView(this);
        label.setText(category);
        label.setTextColor(0xFFE4E4EC);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(6);
        wrap.addView(label, llp);
        return wrap;
    }

    private void renderSpotlight() {
        spotlightResults.removeAllViews();
        String q = spotlightSearch.getText().toString().trim().toLowerCase(Locale.US);
        int shown = 0;

        for (AppEntry app : allApps) {
            if (!q.isEmpty() && !app.label.toLowerCase(Locale.US).contains(q)
                    && !app.packageName.toLowerCase(Locale.US).contains(q)) continue;
            spotlightResults.addView(buildListRow(app));
            shown++;
            if (shown >= 18) break;
        }

        if (!q.isEmpty()) {
            TextView web = new TextView(this);
            web.setText("Search the web for \"" + q + "\"");
            web.setTextColor(0xFF60A5FA);
            web.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            web.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            web.setPadding(dp(16), dp(14), dp(16), dp(14));
            web.setBackground(roundRect(0xFF14141C, dp(18), 0xFF282834, 1));
            web.setOnClickListener(v -> {
                Intent br = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)));
                try { startActivity(br); } catch (Throwable ignored) {}
                closeSpotlight();
            });
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.topMargin = dp(10);
            spotlightResults.addView(web, wlp);
        }
    }

    private View buildListRow(AppEntry app) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setBackground(roundRect(0x99121218, dp(16), 0xFF21212B, 1));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        row.setLayoutParams(rlp);

        ImageView iv = new ImageView(this);
        int sz = dp(42);
        iv.setImageBitmap(iconEngine.getIcon(app, sz, prefs.getIconMode(), prefs.getTintColor()));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
        ilp.rightMargin = dp(12);
        row.addView(iv, ilp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(app.label);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(name);

        TextView cat = new TextView(this);
        cat.setText(app.libraryCategory);
        cat.setTextColor(0xFF7D7D8A);
        cat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        texts.addView(cat);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(v -> {
            closeSpotlight();
            closeOverlay(libraryOverlay);
            launchApp(app);
        });
        return row;
    }

    private void launchApp(AppEntry app) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(app.component);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not open " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void openClockApp() {
        try { startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS)); }
        catch (Throwable t) { openThemeSheet(); }
    }

    private void openDefaultLauncherSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable t) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (Throwable ignored) {}
        }
    }

    private void openLibrary() {
        activeCategoryFilter = null;
        librarySearch.setText("");
        renderLibrary();
        libraryOverlay.setAlpha(0f);
        libraryOverlay.setTranslationY(dp(36));
        libraryOverlay.setVisibility(View.VISIBLE);
        libraryOverlay.animate().alpha(1f).translationY(0f).setDuration(200).start();
    }

    private void openSpotlight() {
        spotlightSearch.setText("");
        renderSpotlight();
        spotlightOverlay.setAlpha(0f);
        spotlightOverlay.setVisibility(View.VISIBLE);
        spotlightOverlay.animate().alpha(1f).setDuration(160).start();
        spotlightSearch.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(spotlightSearch, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSpotlight() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(spotlightSearch.getWindowToken(), 0);
        closeOverlay(spotlightOverlay);
    }

    private void openThemeSheet() {
        themeOverlay.setAlpha(0f);
        themeOverlay.setVisibility(View.VISIBLE);
        themeOverlay.animate().alpha(1f).setDuration(160).start();
    }

    private void closeOverlay(View overlay) {
        overlay.animate().alpha(0f).setDuration(140).withEndAction(() -> overlay.setVisibility(View.GONE)).start();
    }

    private void updateClock() {
        Date now = new Date();
        clockTimeText.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
        clockAmPmText.setText(new SimpleDateFormat("a", Locale.getDefault()).format(now).toUpperCase(Locale.US));
        clockDateText.setText(new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now));
    }

    private void applyClockStyle() {
        String s = prefs.getClockStyle();
        if (Prefs.CLOCK_THIN.equals(s)) {
            clockTimeText.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        } else if (Prefs.CLOCK_BOLD.equals(s)) {
            clockTimeText.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        } else {
            clockTimeText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }
    }

    private void applyWallpaper() {
        String w = prefs.getWallpaper();
        GradientDrawable bg;
        if (Prefs.WALL_MIDNIGHT.equals(w)) {
            bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF0A1426, 0xFF020408, 0xFF000000});
        } else if (Prefs.WALL_CHARCOAL.equals(w)) {
            bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF1A1A20, 0xFF0A0A0D, 0xFF000000});
        } else if (Prefs.WALL_FOREST.equals(w)) {
            bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF081C14, 0xFF020806, 0xFF000000});
        } else {
            bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF000000, 0xFF000000});
        }
        rootFrame.setBackground(bg);
    }

    // ===== UI Helpers =====
    private EditText makeSearchInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFF80808C);
        et.setTextColor(Color.WHITE);
        et.setSingleLine(true);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        et.setPadding(dp(16), dp(10), dp(16), dp(10));
        et.setBackground(roundRect(0xFF1B1B24, dp(18), 0xFF2D2D3A, 1));
        return et;
    }

    private TextView makeChip(String text, int bg, int fg, int stroke) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        tv.setBackground(roundRect(bg, dp(16), stroke, 1));
        return tv;
    }

    private TextView makeSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF8E8E98);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makeChoiceBtn(String text, Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(10), dp(8), dp(10));
        tv.setBackground(roundRect(0xFF1C1C24, dp(14), 0xFF2E2E3A, 1));
        tv.setOnClickListener(v -> action.run());
        return tv;
    }

    private LinearLayout.LayoutParams weightedLp(float weight, int rightMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = dp(rightMarginDp);
        return lp;
    }

    private GradientDrawable roundRect(int fill, float radiusPx, int stroke, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokeDp > 0) d.setStroke(dp(strokeDp), stroke);
        return d;
    }

    private int dp(int val) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics()));
    }
}
