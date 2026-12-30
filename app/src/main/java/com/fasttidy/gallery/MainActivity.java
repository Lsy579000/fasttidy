package com.fasttidy.gallery;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 极速整理 — organizer (整理), time-grouped gallery (图库) and settings (设置).
 * Albums live under DCIM/极速整理/&lt;album&gt;/ and everything in that folder counts as organized.
 */
public class MainActivity extends Activity {
    private static final int REQ_PERM_INITIAL = 1001;
    private static final int REQ_PERM_WRITE_ACTION = 1002;
    private static final int REQ_WRITE = 2001;
    private static final int REQ_DELETE = 2002;
    private static final int REQ_DELETE_COMPAT = 2003;
    private static final int REQ_GAL_DELETE = 2004;

    private static final String PREFS = "fasttidy_prefs";
    private static final String KEY_GUIDE_SEEN = "guide_seen_v1";
    private static final String KEY_CUSTOM_ALBUMS = "custom_albums";
    private static final String KEY_PERM_ASKED = "perm_asked";
    private static final String KEY_FILTER = "filter_mode";
    private static final String KEY_SKIP_ALL_FILES = "skip_all_files";
    private static final String CUSTOM_SEP = "\u001F";

    private static final int FILTER_ALL = 0;
    private static final int FILTER_IMAGE = 1;
    private static final int FILTER_VIDEO = 2;

    private static final int TAB_ORGANIZE = 0;
    private static final int TAB_GALLERY = 1;
    private static final int TAB_SETTINGS = 2;

    private static final int GAL_ALL = 0;
    private static final int GAL_UNSORTED = 1;
    private static final int GAL_SORTED = 2;

    private static final int STATE_NONE = 0;
    private static final int STATE_LOADING = 1;
    private static final int STATE_PERMISSION = 2;
    private static final int STATE_ALL_FILES = 3;
    private static final int STATE_EMPTY = 4;

    private MediaRepository repository;
    private SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ExecutorService moveExecutor;
    private String appVersion = "1.0.0";

    private FrameLayout root;
    private FrameLayout tabHost;
    private FrameLayout organizeTab;
    private LinearLayout organizeContent;
    private FrameLayout galleryTab;
    private SettingsView settingsView;
    private LinearLayout bottomNav;
    private final View[] navItems = new View[3];
    private final ImageView[] navIcons = new ImageView[3];
    private final TextView[] navLabels = new TextView[3];
    private int currentTab = TAB_ORGANIZE;

    // Organizer views
    private LinearLayout albumPanel;
    private FrameLayout albumHeaderWrap;
    private TextView newAlbumBtn;
    private FrameLayout deckArea;
    private SwipeDeckView deck;
    private LinearLayout deckEmpty;
    private TextView deckEmptyTitle;
    private TextView deckEmptySub;
    private TextView deckEmptyPrimary;
    private TextView deckEmptyLink;
    private ThinProgressView progressBar;
    private TextView subtitleView;
    private LinearLayout filterPill;
    private TextView filterLabel;
    private PopupWindow filterPopup;
    private FrameLayout trashButton;
    private ImageView trashIcon;
    private TextView trashBadge;
    private AlbumStripView albumStrip;
    private FrameLayout stateHost;
    private FrameLayout stateWrap;
    private int stateMode = STATE_NONE;

    private LinearLayout snackbar;
    private TextView snackText;
    private TextView snackAction;
    private Runnable snackActionRunnable;
    private Runnable snackHideRunnable;
    private int snackGeneration = 0;

    private TrashSheetView trashSheet;
    private GuideOverlayView guideOverlay;
    private ViewerOverlay viewer;
    private Dialog activeDialog;

    // Gallery
    private MasonryGalleryView galleryView;
    private TextView gallerySubtitle;
    private LinearLayout galleryHead;
    private LinearLayout galleryPillRow;
    private LinearLayout gallerySelectBar;
    private TextView gallerySelectCount;
    private TextView gallerySelectAllBtn;
    private LinearLayout galleryActionBar;
    private final TextView[] galleryPills = new TextView[3];
    private int galleryFilter = GAL_ALL;
    private List<MediaItem> galleryDeleteSnapshot;
    private List<MediaItem> pendingGalleryDelete;

    private final List<MediaItem> allMedia = new ArrayList<>();
    private final List<MediaItem> deckItems = new ArrayList<>();
    private final List<PendingEntry> pending = new ArrayList<>();
    private final List<AlbumInfo> albums = new ArrayList<>();
    private final List<String> customAlbumNames = new ArrayList<>();

    private int movedCount = 0;
    private int deletedCount = 0;
    private int filterMode = FILTER_ALL;
    private boolean loaded = false;
    private boolean loading = false;
    private boolean operationInProgress = false;
    private boolean deletingInProgress = false;
    private boolean hasRequestedPermission = false;
    private boolean reloadAfterSettings = false;
    private int insetTop = 0;
    private int insetBottom = 0;

    private MoveContext pendingMoveCtx;
    private MoveContext lastUndo;
    private boolean pendingDeleteAfterPerm = false;

    private List<PendingEntry> deleteAllSnapshot;
    private List<PendingEntry> deleteQueue;
    private int deleteQueueIndex = 0;
    private List<PendingEntry> deleteSuccesses;
    private PendingEntry compatCurrent;

    private static class MoveContext {
        MediaItem item;
        String fromRel;
        String fromBucket;
        String toRel;
        String toBucket;
        int originalIndex;
        boolean undo;
        boolean grantedRetry;
    }

    private static class LegacyResult {
        String displayName;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyTheme(this);
        repository = new MediaRepository(this);
        moveExecutor = Executors.newSingleThreadExecutor();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        hasRequestedPermission = prefs.getBoolean(KEY_PERM_ASKED, false);
        filterMode = prefs.getInt(KEY_FILTER, FILTER_ALL);
        if (filterMode < FILTER_ALL || filterMode > FILTER_VIDEO) filterMode = FILTER_ALL;
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (v != null && !v.isEmpty()) appVersion = v;
        } catch (Throwable ignored) {}
        loadCustomAlbumNames();
        setupWindow();
        setContentView(buildRoot());
        applyInsets();
        root.post(() -> root.requestApplyInsets());

        if (savedInstanceState != null) {
            int restored = savedInstanceState.getInt("fasttidy_tab", TAB_ORGANIZE);
            if (restored != TAB_ORGANIZE && restored >= 0 && restored <= 2) {
                selectTab(restored, false);
            }
        }

        if (hasMediaPermission()) {
            if (needAllFilesGate()) {
                showAllFilesState();
            } else {
                ensureRootDir();
                startLoad();
            }
        } else {
            showPermissionState();
        }
    }

    // ------------------------------------------------------------------
    // Window, root and static UI
    // ------------------------------------------------------------------

    private void setupWindow() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            w.setNavigationBarColor(Color.TRANSPARENT);
            try {
                w.setStatusBarContrastEnforced(false);
                w.setNavigationBarContrastEnforced(false);
            } catch (Throwable ignored) {}
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            w.setNavigationBarColor(Build.VERSION.SDK_INT >= 27 ? Color.TRANSPARENT : 0xFF0B1220);
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 27) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    /** Toggles light/dark system bar icons so controls stay readable over the black viewer. */
    private void setViewerChrome(boolean viewerOpen) {
        Window w = getWindow();
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                w.getDecorView().setSystemUiVisibility(viewerOpen ? 0
                        : (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
            } else {
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                if (!viewerOpen) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 27) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                w.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    private View buildRoot() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(new BackdropView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        root.addView(shell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tabHost = new FrameLayout(this);
        shell.addView(tabHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildOrganizeTab();
        buildGalleryTab();
        buildSettingsTab();
        tabHost.addView(organizeTab, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabHost.addView(galleryTab, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabHost.addView(settingsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        galleryTab.setVisibility(GONE);
        settingsView.setVisibility(GONE);

        buildBottomNav();
        shell.addView(bottomNav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateNavStyles();

        trashSheet = new TrashSheetView(this);
        root.addView(trashSheet, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        guideOverlay = new GuideOverlayView(this);
        root.addView(guideOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        viewer = new ViewerOverlay(this);
        viewer.setListener(new ViewerOverlay.Listener() {
            @Override
            public void onClosed() {
                setViewerChrome(false);
            }
        });
        root.addView(viewer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            if (top != insetTop || bottom != insetBottom) {
                insetTop = top;
                insetBottom = bottom;
                applyInsets();
            }
            return insets;
        });
        return root;
    }

    private void buildOrganizeTab() {
        organizeTab = new FrameLayout(this);

        organizeContent = new LinearLayout(this);
        organizeContent.setOrientation(LinearLayout.VERTICAL);
        organizeTab.addView(organizeContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        organizeContent.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progressBar = new ThinProgressView(this);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(16));
        progLp.leftMargin = dp(22);
        progLp.rightMargin = dp(22);
        progLp.topMargin = dp(2);
        organizeContent.addView(progressBar, progLp);

        deckArea = new FrameLayout(this);
        LinearLayout.LayoutParams deckLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        organizeContent.addView(deckArea, deckLp);

        deck = new SwipeDeckView(this, repository);
        deck.setPadding(dp(18), dp(8), dp(18), dp(8));
        deckArea.addView(deck, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        deck.setListener(new SwipeDeckView.Listener() {
            @Override
            public void onIndexChanged(int index) {
                updateHeader(false);
                updateDeckEmpty();
                albumStrip.setCurrentBucket(currentBucketName());
            }

            @Override
            public void onItemSwipedUp(MediaItem item, int oldIndex) {
                handleSwipedUp(item, oldIndex);
            }

            @Override
            public void onEdgeReached(int direction) {
                toast(direction < 0 ? "已经是最后一张了" : "已经是第一张了");
            }

            @Override
            public void onGestureStart() {
                hideSnackbar(false);
            }

            @Override
            public void onCardTap(MediaItem item) {
                if (item == null) return;
                if (item.isVideo) {
                    openFullscreenVideo(item);
                } else {
                    openViewer(Collections.singletonList(item), 0);
                }
            }

            @Override
            public void onVideoError(MediaItem item) {
                toast("这个视频暂时无法播放");
            }

            @Override
            public void onCardInfo(MediaItem item) {
                showCardInfo(item);
            }
        });

        buildDeckEmptyView();
        deckArea.addView(deckEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        deckEmpty.setVisibility(GONE);

        buildSnackbar();

        albumPanel = new LinearLayout(this);
        albumPanel.setOrientation(LinearLayout.VERTICAL);
        albumPanel.setBackground(topRounded(Ui.SURFACE, 28));
        albumPanel.setElevation(dp(12));
        albumPanel.setClipChildren(false);
        albumPanel.setClipToPadding(false);
        organizeContent.addView(albumPanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        buildAlbumPanel();

        stateHost = new FrameLayout(this);
        stateHost.setVisibility(GONE);
        stateHost.setClickable(true);
        stateHost.setBackgroundColor(Ui.BG);
        organizeTab.addView(stateHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildGalleryTab() {
        galleryTab = new FrameLayout(this);
        galleryTab.setClickable(true);
        galleryTab.setBackgroundColor(Ui.BG);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        galleryTab.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        galleryHead = new LinearLayout(this);
        galleryHead.setOrientation(LinearLayout.VERTICAL);
        galleryHead.setPadding(dp(20), dp(10), dp(20), dp(2));
        TextView title = Ui.text(this, "图库", 26f, Ui.TEXT, Ui.BOLD);
        galleryHead.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        gallerySubtitle = Ui.text(this, "按时间浏览全部照片和视频", 12.5f, Ui.TEXT2, Ui.MEDIUM);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(5);
        galleryHead.addView(gallerySubtitle, subLp);
        col.addView(galleryHead, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 相册分类：全部 / 未整理 / 已整理
        galleryPillRow = new LinearLayout(this);
        galleryPillRow.setOrientation(LinearLayout.HORIZONTAL);
        galleryPillRow.setGravity(Gravity.CENTER_VERTICAL);
        galleryPillRow.setPadding(dp(20), dp(10), dp(20), dp(4));
        String[] pillTexts = {"全部", "未整理", "已整理"};
        for (int i = 0; i < pillTexts.length; i++) {
            final int mode = i;
            TextView pill = Ui.text(this, pillTexts[i], 13f, Ui.TEXT2, Ui.MEDIUM);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(16), dp(7), dp(16), dp(8));
            pill.setClickable(true);
            Ui.pressable(pill);
            pill.setOnClickListener(v -> setGalleryFilter(mode));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < pillTexts.length - 1) plp.rightMargin = dp(8);
            galleryPillRow.addView(pill, plp);
            galleryPills[i] = pill;
        }
        col.addView(galleryPillRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateGalleryPills();

        // 多选状态栏：已选 N 项 / 全选 / 取消
        gallerySelectBar = new LinearLayout(this);
        gallerySelectBar.setOrientation(LinearLayout.HORIZONTAL);
        gallerySelectBar.setGravity(Gravity.CENTER_VERTICAL);
        gallerySelectBar.setPadding(dp(20), dp(10), dp(14), dp(4));
        gallerySelectBar.setVisibility(GONE);
        gallerySelectCount = Ui.text(this, "已选 0 项", 17f, Ui.TEXT, Ui.BOLD);
        gallerySelectBar.addView(gallerySelectCount, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gallerySelectAllBtn = Ui.text(this, "全选", 13f, Ui.PRIMARY, Ui.MEDIUM);
        gallerySelectAllBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        gallerySelectAllBtn.setClickable(true);
        Ui.pressable(gallerySelectAllBtn);
        gallerySelectAllBtn.setOnClickListener(v -> onGallerySelectAllClicked());
        gallerySelectBar.addView(gallerySelectAllBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView cancelSel = Ui.text(this, "取消", 13f, Ui.TEXT2, Ui.MEDIUM);
        cancelSel.setPadding(dp(12), dp(6), dp(12), dp(6));
        cancelSel.setClickable(true);
        Ui.pressable(cancelSel);
        cancelSel.setOnClickListener(v -> {
            if (galleryView != null) galleryView.exitSelection();
        });
        gallerySelectBar.addView(cancelSel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(gallerySelectBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        galleryView = new MasonryGalleryView(this, repository);
        galleryView.setListener(new MasonryGalleryView.Listener() {
            @Override
            public void onItemClick(MediaItem item, int index) {
                onGalleryItemClick(item);
            }

            @Override
            public void onSelectionChanged(int count) {
                onGallerySelectionChanged(count);
            }
        });
        col.addView(galleryView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 多选操作栏：删除 / 整理到相册 / 移回未整理
        galleryActionBar = new LinearLayout(this);
        galleryActionBar.setOrientation(LinearLayout.HORIZONTAL);
        galleryActionBar.setGravity(Gravity.CENTER_VERTICAL);
        galleryActionBar.setBackgroundColor(Ui.SURFACE);
        galleryActionBar.setElevation(dp(10));
        galleryActionBar.setPadding(dp(12), dp(9), dp(12), dp(10));
        galleryActionBar.setVisibility(GONE);
        galleryActionBar.addView(makeGalleryAction("删除", R.drawable.ic_trash, Ui.DANGER, Ui.DANGER_SOFT, new Runnable() {
            @Override
            public void run() {
                onGalleryDelete();
            }
        }), galleryActionLp(0));
        galleryActionBar.addView(makeGalleryAction("整理到相册", R.drawable.ic_folder, Ui.PRIMARY, Ui.PRIMARY_SOFT, new Runnable() {
            @Override
            public void run() {
                onGalleryMoveToAlbum();
            }
        }), galleryActionLp(dp(8)));
        galleryActionBar.addView(makeGalleryAction("移回未整理", R.drawable.ic_swap, Ui.TEXT, Ui.PILL_BG, new Runnable() {
            @Override
            public void run() {
                onGalleryMoveBack();
            }
        }), galleryActionLp(dp(8)));
        col.addView(galleryActionBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout.LayoutParams galleryActionLp(int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        lp.leftMargin = leftMargin;
        return lp;
    }

    private View makeGalleryAction(String label, int iconRes, int tint, int bg, final Runnable action) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(Ui.round(bg, 14, this));
        btn.setClickable(true);
        Ui.pressable(btn);
        ImageView ic = Ui.icon(this, iconRes, tint, 17);
        btn.addView(ic, new LinearLayout.LayoutParams(dp(17), dp(17)));
        TextView tv = Ui.text(this, label, 13f, tint, Ui.MEDIUM);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.leftMargin = dp(6);
        btn.addView(tv, tLp);
        btn.setOnClickListener(v -> action.run());
        return btn;
    }

    private void buildSettingsTab() {
        settingsView = new SettingsView(this);
        settingsView.setListener(new SettingsView.Listener() {
            @Override
            public void onGrantAllFiles() {
                if (hasAllFilesAccess()) {
                    toast("已开启所有文件访问权限");
                } else {
                    openAllFilesSettings();
                }
            }

            @Override
            public void onMediaPermission() {
                if (hasMediaPermission()) {
                    openAppSettings();
                } else {
                    requestInitialPermissions();
                }
            }

            @Override
            public void onCopyPath(String path) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("path", path));
                        toast("已复制存储路径");
                    }
                } catch (Throwable t) {
                    toast("复制失败");
                }
            }

            @Override
            public void onRescan() {
                if (!hasMediaPermission()) {
                    selectTab(TAB_ORGANIZE, true);
                    showPermissionState();
                    return;
                }
                if (needAllFilesGate()) {
                    selectTab(TAB_ORGANIZE, true);
                    showAllFilesState();
                    return;
                }
                ensureRootDir();
                if (!loading) startLoad();
                toast("正在重新扫描本地媒体…");
            }

            @Override
            public void onClearCache() {
                repository.clearCaches();
                if (galleryView != null) galleryView.invalidate();
                toast("已清除缩略图缓存");
            }

            @Override
            public void onShowGuide() {
                selectTab(TAB_ORGANIZE, true);
                showGuide();
            }

            @Override
            public void onToggleLog(boolean enabled) {
                MoveLog.setEnabled(MainActivity.this, enabled);
                toast(enabled ? "已开启移动日志" : "已暂停记录移动日志");
                refreshSettings();
            }

            @Override
            public void onOpenLog() {
                List<String> lines = MoveLog.entries(MainActivity.this);
                activeDialog = Dialogs.moveLog(MainActivity.this, lines);
                activeDialog.setOnDismissListener(d -> activeDialog = null);
            }

            @Override
            public void onClearLog() {
                int count = MoveLog.count(MainActivity.this);
                if (count == 0) {
                    toast("暂无日志可清空");
                    return;
                }
                activeDialog = Dialogs.confirmClearLog(MainActivity.this, count, new Dialogs.OnConfirm() {
                    @Override
                    public void onConfirm() {
                        MoveLog.clear(MainActivity.this);
                        toast("移动日志已清空");
                        refreshSettings();
                    }
                });
                activeDialog.setOnDismissListener(d -> activeDialog = null);
            }

            @Override
            public void onPickTheme(String themeId) {
                if (themeId == null || themeId.equals(Ui.currentThemeId)) return;
                Ui.saveTheme(MainActivity.this, themeId);
                recreate();
            }
        });
    }

    private void buildBottomNav() {
        bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.VERTICAL);
        bottomNav.setBackgroundColor(Ui.SURFACE);
        bottomNav.setElevation(dp(14));

        View divider = new View(this);
        divider.setBackgroundColor(Ui.STROKE);
        bottomNav.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.8f))));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int[] icons = {R.drawable.ic_nav_organize, R.drawable.ic_nav_gallery, R.drawable.ic_nav_settings};
        String[] labels = {"整理", "图库", "设置"};
        for (int i = 0; i < 3; i++) {
            final int tab = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(0, dp(8), 0, dp(7));
            item.setClickable(true);
            item.setBackground(Ui.rippleBounded(16, this));
            item.setOnClickListener(v -> selectTab(tab, true));

            ImageView icon = Ui.icon(this, icons[i], Ui.TEXT3, 23);
            item.addView(icon, new LinearLayout.LayoutParams(dp(23), dp(23)));
            TextView label = Ui.text(this, labels[i], 11f, Ui.TEXT3, Ui.REGULAR);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(3);
            item.addView(label, lLp);

            navItems[i] = item;
            navIcons[i] = icon;
            navLabels[i] = label;
            row.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private void updateNavStyles() {
        for (int i = 0; i < 3; i++) {
            boolean sel = i == currentTab;
            navIcons[i].setColorFilter(sel ? Ui.PRIMARY : Ui.TEXT3);
            navLabels[i].setTextColor(sel ? Ui.PRIMARY : Ui.TEXT3);
            navLabels[i].setTypeface(sel ? Ui.MEDIUM : Ui.REGULAR);
        }
    }

    private void selectTab(int tab, boolean fromUser) {
        if (tab < 0 || tab > 2) return;
        if (filterPopup != null && filterPopup.isShowing()) filterPopup.dismiss();
        if (tab == currentTab) {
            if (tab == TAB_SETTINGS) refreshSettings();
            if (tab == TAB_GALLERY && galleryView != null) refreshGallery();
            return;
        }
        if (currentTab == TAB_ORGANIZE) {
            if (deck != null) deck.pausePlayback();
            hideSnackbar(false);
        }
        if (currentTab == TAB_GALLERY && tab != TAB_GALLERY && galleryView != null && galleryView.isSelecting()) {
            galleryView.exitSelection();
        }
        currentTab = tab;
        organizeTab.setVisibility(tab == TAB_ORGANIZE ? VISIBLE : GONE);
        galleryTab.setVisibility(tab == TAB_GALLERY ? VISIBLE : GONE);
        settingsView.setVisibility(tab == TAB_SETTINGS ? VISIBLE : GONE);
        updateNavStyles();
        if (tab == TAB_SETTINGS) refreshSettings();
        if (tab == TAB_GALLERY) refreshGallery();
    }

    private void openAllFilesSettings() {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            reloadAfterSettings = true;
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable t) {
            try {
                Intent i2 = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                startActivity(i2);
            } catch (Throwable t2) {
                reloadAfterSettings = false;
                toast("无法打开系统设置");
            }
        }
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(8), dp(14), dp(4));
        header.setClipChildren(false);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        header.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = Ui.text(this, "极速整理", 25f, Ui.TEXT, Ui.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subtitleView = Ui.text(this, "正在读取本地相册…", 12.5f, Ui.TEXT2, Ui.MEDIUM);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(6);
        left.addView(subtitleView, subLp);

        // Filter dropdown (left of the "?" button)
        filterPill = new LinearLayout(this);
        filterPill.setOrientation(LinearLayout.HORIZONTAL);
        filterPill.setGravity(Gravity.CENTER_VERTICAL);
        filterPill.setBackground(Ui.roundStroke(Ui.SURFACE, 100, Ui.STROKE, 1f, this));
        filterPill.setElevation(dp(2));
        filterPill.setPadding(dp(11), dp(8), dp(8), dp(8));
        filterLabel = Ui.text(this, filterLabelText(), 12.5f, Ui.TEXT, Ui.MEDIUM);
        filterLabel.setSingleLine(true);
        filterPill.addView(filterLabel, new LinearLayout.LayoutParams(
                GroupWrap(), ViewGroup.LayoutParams.WRAP_CONTENT));
        ImageView chev = Ui.icon(this, R.drawable.ic_chevron_down, Ui.TEXT2, 14);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(14), dp(14));
        chevLp.leftMargin = dp(2);
        filterPill.addView(chev, chevLp);
        filterPill.setClickable(true);
        Ui.pressable(filterPill);
        filterPill.setOnClickListener(v -> showFilterPopup());
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                GroupWrap(), GroupWrap());
        pillLp.rightMargin = dp(7);
        header.addView(filterPill, pillLp);

        FrameLayout help = new FrameLayout(this);
        help.setBackground(Ui.circleStroke(Ui.SURFACE, Ui.STROKE, 1f, this));
        help.setElevation(dp(2));
        TextView q = Ui.text(this, "?", 17f, Ui.TEXT2, Ui.BOLD);
        q.setGravity(Gravity.CENTER);
        help.addView(q, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        help.setClickable(true);
        Ui.pressable(help);
        help.setOnClickListener(v -> {
            hideSnackbar(false);
            showGuide();
        });
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        helpLp.rightMargin = dp(6);
        header.addView(help, helpLp);

        trashButton = new FrameLayout(this);
        trashButton.setClipChildren(false);
        trashButton.setBackground(Ui.circleStroke(Ui.SURFACE, Ui.STROKE, 1f, this));
        trashButton.setElevation(dp(2));
        trashIcon = Ui.icon(this, R.drawable.ic_trash, Ui.TEXT2, 20);
        trashButton.addView(trashIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        trashBadge = Ui.text(this, "0", 10f, 0xFFFFFFFF, Ui.BOLD);
        trashBadge.setGravity(Gravity.CENTER);
        trashBadge.setBackground(Ui.circle(Ui.DANGER));
        trashBadge.setPadding(dp(5), 0, dp(5), 0);
        trashBadge.setVisibility(GONE);
        FrameLayout.LayoutParams tbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(18), Gravity.TOP | Gravity.END);
        tbLp.topMargin = -dp(2);
        tbLp.rightMargin = -dp(2);
        trashBadge.setMinimumWidth(dp(18));
        trashButton.addView(trashBadge, tbLp);
        trashButton.setClickable(true);
        Ui.pressable(trashButton);
        trashButton.setOnClickListener(v -> openTrashSheet());
        LinearLayout.LayoutParams trashLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        header.addView(trashButton, trashLp);

        return header;
    }

    private static int GroupWrap() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }

    private String filterLabelText() {
        if (filterMode == FILTER_IMAGE) return "仅图片";
        if (filterMode == FILTER_VIDEO) return "仅视频";
        return "图片视频";
    }

    private void showFilterPopup() {
        if (filterPopup != null && filterPopup.isShowing()) {
            filterPopup.dismiss();
            return;
        }
        final int[] values = {FILTER_ALL, FILTER_IMAGE, FILTER_VIDEO};
        final String[] labels = {"图片视频", "仅图片", "仅视频"};
        final int[] icons = {R.drawable.ic_photo, R.drawable.ic_image, R.drawable.ic_video};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.round(Ui.SURFACE, 16, this));
        box.setElevation(dp(10));
        box.setPadding(dp(6), dp(6), dp(6), dp(6));

        final PopupWindow pw = new PopupWindow(box, dp(184), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        for (int i = 0; i < values.length; i++) {
            final int mode = values[i];
            boolean sel = mode == filterMode;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(11), dp(10), dp(11));
            row.setBackground(Ui.rippleBounded(12, this));
            ImageView ic = Ui.icon(this, icons[i], sel ? Ui.PRIMARY : Ui.TEXT2, 18);
            row.addView(ic, new LinearLayout.LayoutParams(dp(18), dp(18)));
            TextView tv = Ui.text(this, labels[i], 13.2f, sel ? Ui.PRIMARY : Ui.TEXT,
                    sel ? Ui.MEDIUM : Ui.REGULAR);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tvLp.leftMargin = dp(9);
            row.addView(tv, tvLp);
            if (sel) {
                ImageView ck = Ui.icon(this, R.drawable.ic_check, Ui.PRIMARY, 16);
                row.addView(ck, new LinearLayout.LayoutParams(dp(16), dp(16)));
            }
            row.setClickable(true);
            row.setOnClickListener(v -> {
                pw.dismiss();
                setFilterMode(mode);
            });
            box.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        pw.setOutsideTouchable(true);
        pw.setElevation(dp(10));
        pw.setOnDismissListener(() -> filterPopup = null);
        filterPopup = pw;
        int xoff = filterPill.getWidth() - dp(184) + dp(8);
        pw.showAsDropDown(filterPill, xoff, dp(4));
    }

    private void setFilterMode(int mode) {
        if (mode == filterMode) return;
        MediaItem cur = currentDeckItem();
        filterMode = mode;
        prefs.edit().putInt(KEY_FILTER, mode).apply();
        filterLabel.setText(filterLabelText());
        filterLabel.animate().cancel();
        filterLabel.setScaleX(0.86f);
        filterLabel.setScaleY(0.86f);
        filterLabel.animate().scaleX(1f).scaleY(1f).setDuration(180)
                .setInterpolator(new OvershootInterpolator(2f)).start();
        rebuildDeckList();
        int newIndex = 0;
        if (cur != null) {
            int at = deckItems.indexOf(cur);
            if (at >= 0) newIndex = at;
        }
        deck.setData(deckItems, newIndex);
        updateAllUi(true);
    }

    private void buildAlbumPanel() {
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(dp(20), dp(2), dp(16), 0);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        headerRow.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = Ui.text(this, "存到相册", 16.5f, Ui.TEXT, Ui.BOLD);
        left.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = Ui.text(this, "点击归档 · 长按拖动排序，长按不动可删除", 11.0f, Ui.TEXT2, Ui.REGULAR);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(3);
        left.addView(hint, hintLp);

        newAlbumBtn = Ui.text(this, "＋ 新建相册", 12.5f, Ui.PRIMARY, Ui.MEDIUM);
        newAlbumBtn.setBackground(Ui.round(Ui.PRIMARY_SOFT, 100, this));
        newAlbumBtn.setPadding(dp(12), dp(8), dp(12), dp(9));
        newAlbumBtn.setGravity(Gravity.CENTER);
        newAlbumBtn.setClickable(true);
        Ui.pressable(newAlbumBtn);
        newAlbumBtn.setOnClickListener(v -> showNewAlbumDialog());
        headerRow.addView(newAlbumBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Header is wrapped so the undo snackbar can sit on the right, vertically centered,
        // replacing the "new album" pill while visible.
        albumHeaderWrap = new FrameLayout(this);
        albumHeaderWrap.setClipChildren(false);
        albumHeaderWrap.setClipToPadding(false);
        albumHeaderWrap.addView(headerRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (snackbar != null) {
            FrameLayout.LayoutParams snackLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.END | Gravity.CENTER_VERTICAL);
            snackLp.rightMargin = dp(12);
            albumHeaderWrap.addView(snackbar, snackLp);
        }
        albumPanel.addView(albumHeaderWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        albumStrip = new AlbumStripView(this);
        albumStrip.setListener(new AlbumStripView.Listener() {
            @Override
            public void onAlbumClick(AlbumInfo album) {
                onAlbumTapped(album);
            }

            @Override
            public void onAlbumLongClick(AlbumInfo album) {
                onAlbumLongPressed(album);
            }

            @Override
            public void onAlbumReordered(List<String> names) {
                onAlbumsReordered(names);
            }
        });
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104));
        stripLp.topMargin = dp(8);
        albumPanel.addView(albumStrip, stripLp);
    }

    private void buildDeckEmptyView() {
        deckEmpty = new LinearLayout(this);
        deckEmpty.setOrientation(LinearLayout.VERTICAL);
        deckEmpty.setGravity(Gravity.CENTER_HORIZONTAL);
        deckEmpty.setPadding(dp(30), dp(8), dp(30), dp(16));
        deckEmpty.setClickable(true);

        IllustrationView ill = new IllustrationView(this, IllustrationView.STYLE_DONE);
        deckEmpty.addView(ill, new LinearLayout.LayoutParams(dp(210), dp(142)));

        deckEmptyTitle = Ui.text(this, "全部整理完成！", 19f, Ui.TEXT, Ui.BOLD);
        deckEmptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(6);
        deckEmpty.addView(deckEmptyTitle, tLp);

        deckEmptySub = Ui.text(this, "", 12.8f, Ui.TEXT2, Ui.REGULAR);
        deckEmptySub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(7);
        deckEmpty.addView(deckEmptySub, sLp);

        deckEmptyPrimary = Ui.text(this, "重新扫描本地相册", 14f, 0xFFFFFFFF, Ui.MEDIUM);
        deckEmptyPrimary.setGravity(Gravity.CENTER);
        deckEmptyPrimary.setBackground(Ui.primaryGradient(100,
                GradientDrawable.Orientation.LEFT_RIGHT, this));
        deckEmptyPrimary.setPadding(dp(24), dp(12), dp(24), dp(13));
        deckEmptyPrimary.setClickable(true);
        Ui.pressable(deckEmptyPrimary);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = dp(16);
        deckEmpty.addView(deckEmptyPrimary, pLp);

        deckEmptyLink = Ui.text(this, "查看待删除", 12.5f, Ui.PRIMARY, Ui.MEDIUM);
        deckEmptyLink.setPadding(dp(12), dp(8), dp(12), dp(8));
        deckEmptyLink.setClickable(true);
        deckEmptyLink.setOnClickListener(v -> openTrashSheet());
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.topMargin = dp(6);
        deckEmpty.addView(deckEmptyLink, lLp);
    }

    private void buildSnackbar() {
        snackbar = new LinearLayout(this);
        snackbar.setOrientation(LinearLayout.HORIZONTAL);
        snackbar.setGravity(Gravity.CENTER_VERTICAL);
        snackbar.setBackground(Ui.round(0xF20B1220, 100, this));
        snackbar.setElevation(dp(10));
        snackbar.setPadding(dp(16), dp(6), dp(6), dp(6));
        snackbar.setVisibility(GONE);
        snackbar.setAlpha(0f);

        snackText = Ui.text(this, "", 12.8f, 0xFFFFFFFF, Ui.MEDIUM);
        snackText.setSingleLine(true);
        snackText.setEllipsize(TextUtils.TruncateAt.END);
        snackText.setMaxWidth(dp(146));
        snackbar.addView(snackText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        snackAction = Ui.text(this, "", 12.8f, Ui.SNACK_ACTION, Ui.BOLD);
        snackAction.setBackground(Ui.round(0x26FFFFFF, 100, this));
        snackAction.setPadding(dp(10), dp(6), dp(10), dp(7));
        snackAction.setClickable(true);
        snackAction.setVisibility(GONE);
        snackAction.setOnClickListener(v -> {
            Runnable action = snackActionRunnable;
            snackActionRunnable = null;
            hideSnackbar(true);
            if (action != null) action.run();
        });
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionLp.leftMargin = dp(8);
        snackbar.addView(snackAction, actionLp);
    }

    private GradientDrawable topRounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        float r = Ui.dpF(this, radiusDp);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return d;
    }

    private void applyInsets() {
        if (organizeContent != null) organizeContent.setPadding(0, insetTop, 0, 0);
        if (galleryTab != null) galleryTab.setPadding(0, insetTop, 0, 0);
        if (settingsView != null) settingsView.setPadding(0, insetTop, 0, insetBottom + dp(10));
        if (albumPanel != null) albumPanel.setPadding(0, dp(10), 0, dp(10));
        if (bottomNav != null) bottomNav.setPadding(0, 0, 0, insetBottom);
        if (trashSheet != null) trashSheet.setBottomInset(insetBottom);
        if (guideOverlay != null) guideOverlay.setInsets(insetTop, insetBottom);
        if (viewer != null) viewer.applyInsets(insetTop, insetBottom);
        if (stateWrap != null) stateWrap.setPadding(0, insetTop, 0, 0);
        applyDeckWidth();
    }

    /** Keeps the organizer card a comfortable width on tablets and freeform windows. */
    private void applyDeckWidth() {
        if (deck == null) return;
        int w = getResources().getDisplayMetrics().widthPixels;
        int side = Math.max(dp(18), Math.round((w - dp(540)) / 2f));
        deck.setPadding(side, dp(8), side, dp(8));
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyInsets();
        if (galleryView != null) galleryView.invalidate();
    }

    // ------------------------------------------------------------------
    // Storage root & permissions
    // ------------------------------------------------------------------

    private boolean hasAllFilesAccess() {
        if (Build.VERSION.SDK_INT < 30) return false;
        try {
            return Environment.isExternalStorageManager();
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean needAllFilesGate() {
        return Build.VERSION.SDK_INT >= 30
                && !hasAllFilesAccess()
                && !prefs.getBoolean(KEY_SKIP_ALL_FILES, false);
    }

    private void ensureRootDir() {
        try {
            File rootDir = StorageLayout.rootDir();
            if (!rootDir.exists()) rootDir.mkdirs();
        } catch (Throwable ignored) {}
    }

    private boolean hasMediaPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            boolean images = checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
            boolean videos = checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
            boolean selected = Build.VERSION.SDK_INT >= 34
                    && checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
            return images || videos || selected;
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasPartialOnlyAccess() {
        if (Build.VERSION.SDK_INT < 34) return false;
        boolean full = checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        boolean selected = checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
        return !full && selected;
    }

    private boolean isPermanentlyDenied() {
        if (!hasRequestedPermission || hasMediaPermission()) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            boolean img = shouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_IMAGES);
            boolean vid = shouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_VIDEO);
            return !img && !vid;
        }
        return !shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private String[] initialPermissions() {
        if (Build.VERSION.SDK_INT >= 34) {
            return new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            };
        }
        if (Build.VERSION.SDK_INT == 33) {
            return new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO
            };
        }
        if (Build.VERSION.SDK_INT <= 28) {
            return new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            };
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private void requestInitialPermissions() {
        hasRequestedPermission = true;
        prefs.edit().putBoolean(KEY_PERM_ASKED, true).apply();
        requestPermissions(initialPermissions(), REQ_PERM_INITIAL);
    }

    private void openAppSettings() {
        try {
            reloadAfterSettings = true;
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            reloadAfterSettings = false;
            toast("无法打开系统设置");
        }
    }

    private LinearLayout showStateBase(int mode) {
        stateMode = mode;
        stateHost.removeAllViews();
        stateHost.setVisibility(VISIBLE);
        stateHost.setClickable(true);
        organizeContent.setVisibility(GONE);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        stateWrap = new FrameLayout(this);
        stateWrap.setPadding(0, insetTop, 0, 0);
        sv.addView(stateWrap, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(28), dp(18), dp(28), dp(18));
        stateWrap.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        stateHost.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return content;
    }

    private void hideState() {
        stateMode = STATE_NONE;
        stateWrap = null;
        stateHost.removeAllViews();
        stateHost.setVisibility(GONE);
        organizeContent.setVisibility(VISIBLE);
        organizeContent.setAlpha(0f);
        organizeContent.animate().alpha(1f).setDuration(260).start();
    }

    private TextView makePrimaryButton(String label) {
        TextView btn = Ui.text(this, label, 15.5f, Color.WHITE, Ui.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(Ui.primaryGradient(17,
                GradientDrawable.Orientation.LEFT_RIGHT, this));
        btn.setClickable(true);
        Ui.pressable(btn);
        return btn;
    }

    private void showLoadingState() {
        LinearLayout content = showStateBase(STATE_LOADING);

        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(Ui.gradient(new int[]{Ui.GRAD_START, Ui.GRAD_END}, 25,
                GradientDrawable.Orientation.TL_BR, this));
        logo.setElevation(dp(8));
        ImageView fg = new ImageView(this);
        fg.setImageResource(R.drawable.ic_launcher_foreground);
        logo.addView(fg, new FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER));
        content.addView(logo, new LinearLayout.LayoutParams(dp(82), dp(82)));

        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminate(true);
        pb.setIndeterminateTintList(ColorStateList.valueOf(Ui.PRIMARY));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        pbLp.topMargin = dp(24);
        content.addView(pb, pbLp);

        TextView t = Ui.text(this, "正在读取本地相册…", 15f, Ui.TEXT, Ui.MEDIUM);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(14);
        content.addView(t, tLp);

        TextView sub = Ui.text(this, "只在本机读取，不会上传任何内容", 12f, Ui.TEXT3, Ui.REGULAR);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(6);
        content.addView(sub, sLp);
    }

    private void showPermissionState() {
        final boolean permanent = isPermanentlyDenied();
        LinearLayout content = showStateBase(STATE_PERMISSION);

        IllustrationView ill = new IllustrationView(this, IllustrationView.STYLE_PERMISSION);
        content.addView(ill, new LinearLayout.LayoutParams(dp(248), dp(164)));

        TextView title = Ui.text(this, "让整理，从本地开始", 21f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(10);
        content.addView(title, titleLp);

        TextView desc = Ui.text(this, "需要读取本机照片和视频，才能帮你快速分类、移动和清理。", 13.5f, Ui.TEXT2, Ui.REGULAR);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(10);
        content.addView(desc, descLp);

        LinearLayout privacy = new LinearLayout(this);
        privacy.setOrientation(LinearLayout.VERTICAL);
        privacy.setBackground(Ui.roundStroke(Ui.SURFACE, 20, Ui.STROKE, 1f, this));
        privacy.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pvLp.topMargin = dp(18);
        content.addView(privacy, pvLp);

        privacy.addView(privacyRow(R.drawable.ic_shield, Ui.PRIMARY, "仅访问本机照片与视频"));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        privacy.addView(new View(this), gap);
        privacy.addView(privacyRow(R.drawable.ic_check, Ui.MINT, "不联网、不上传、不收集任何内容"));

        TextView primary = makePrimaryButton(permanent ? "前往系统设置开启权限" : (hasRequestedPermission ? "重新授权" : "允许访问相册"));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        btnLp.topMargin = dp(22);
        content.addView(primary, btnLp);
        primary.setOnClickListener(v -> {
            if (permanent) openAppSettings();
            else requestInitialPermissions();
        });

        if (permanent) {
            TextView again = Ui.text(this, "重新授权", 13f, Ui.PRIMARY, Ui.MEDIUM);
            again.setPadding(dp(12), dp(10), dp(12), dp(10));
            again.setGravity(Gravity.CENTER);
            again.setClickable(true);
            again.setOnClickListener(v -> requestInitialPermissions());
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aLp.topMargin = dp(6);
            content.addView(again, aLp);
        }

        TextView footer = Ui.text(this, "你可以随时在系统设置中撤回权限", 11.5f, Ui.TEXT3, Ui.REGULAR);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(12);
        content.addView(footer, footLp);
    }

    private void showAllFilesState() {
        LinearLayout content = showStateBase(STATE_ALL_FILES);

        IllustrationView ill = new IllustrationView(this, IllustrationView.STYLE_PERMISSION);
        content.addView(ill, new LinearLayout.LayoutParams(dp(236), dp(154)));

        TextView title = Ui.text(this, "开启免确认移动", 21f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(8);
        content.addView(title, titleLp);

        TextView desc = Ui.text(this, "把照片、视频移动到 DCIM/极速整理 时，系统每次都会弹出确认框。\n开启「所有文件访问权限」后，移动和建相册文件夹都会静默完成。", 13.2f, Ui.TEXT2, Ui.REGULAR);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(10);
        content.addView(desc, descLp);

        LinearLayout privacy = new LinearLayout(this);
        privacy.setOrientation(LinearLayout.VERTICAL);
        privacy.setBackground(Ui.roundStroke(Ui.SURFACE, 20, Ui.STROKE, 1f, this));
        privacy.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pvLp.topMargin = dp(16);
        content.addView(privacy, pvLp);

        privacy.addView(privacyRow(R.drawable.ic_folder, Ui.PRIMARY, "相册保存在 DCIM/极速整理/<相册名>"));
        privacy.addView(new View(this), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        privacy.addView(privacyRow(R.drawable.ic_check, Ui.MINT, "仅用于你亲手选择的移动、重命名和删除"));
        privacy.addView(new View(this), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        privacy.addView(privacyRow(R.drawable.ic_shield, Ui.PRIMARY, "不联网、不上传任何内容"));

        TextView primary = makePrimaryButton("开启所有文件访问权限");
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        btnLp.topMargin = dp(20);
        content.addView(primary, btnLp);
        primary.setOnClickListener(v -> openAllFilesSettings());

        TextView skip = Ui.text(this, "暂不开启，先继续整理（移动时会弹出系统确认）", 12.5f, Ui.TEXT2, Ui.MEDIUM);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(dp(10), dp(13), dp(10), dp(10));
        skip.setClickable(true);
        skip.setOnClickListener(v -> {
            prefs.edit().putBoolean(KEY_SKIP_ALL_FILES, true).apply();
            ensureRootDir();
            startLoad();
        });
        LinearLayout.LayoutParams skipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        skipLp.topMargin = dp(6);
        content.addView(skip, skipLp);

        TextView footer = Ui.text(this, "稍后可在「设置 → 免确认移动」中开启", 11.5f, Ui.TEXT3, Ui.REGULAR);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(8);
        content.addView(footer, footLp);
    }

    private void showEmptyState() {
        LinearLayout content = showStateBase(STATE_EMPTY);
        IllustrationView ill = new IllustrationView(this, IllustrationView.STYLE_EMPTY);
        content.addView(ill, new LinearLayout.LayoutParams(dp(228), dp(156)));

        TextView title = Ui.text(this, "还没有可整理的内容", 19f, Ui.TEXT, Ui.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(8);
        content.addView(title, tLp);

        TextView desc = Ui.text(this, "先拍几张照片，或把图片、视频保存到手机\n再回来整理你的相册吧", 13f, Ui.TEXT2, Ui.REGULAR);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(9);
        content.addView(desc, dLp);

        TextView primary = makePrimaryButton("重新扫描");
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        btnLp.topMargin = dp(22);
        content.addView(primary, btnLp);
        primary.setOnClickListener(v -> startLoad());

        if (hasPartialOnlyAccess()) {
            TextView manage = Ui.text(this, "只允许了部分照片访问？管理访问权限", 12.5f, Ui.PRIMARY, Ui.MEDIUM);
            manage.setPadding(dp(10), dp(12), dp(10), dp(10));
            manage.setGravity(Gravity.CENTER);
            manage.setClickable(true);
            manage.setOnClickListener(v -> openAppSettings());
            content.addView(manage, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private View privacyRow(int iconRes, int tint, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        ImageView icon = Ui.icon(this, iconRes, tint, 18);
        row.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView tv = Ui.text(this, text, 12.5f, Ui.TEXT2, Ui.MEDIUM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(9);
        row.addView(tv, lp);
        return row;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERM_INITIAL) {
            if (hasMediaPermission()) {
                if (needAllFilesGate()) {
                    showAllFilesState();
                } else {
                    ensureRootDir();
                    startLoad();
                }
            } else {
                showPermissionState();
            }
        } else if (requestCode == REQ_PERM_WRITE_ACTION) {
            boolean granted = checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
            if (pendingGalleryDelete != null) {
                List<MediaItem> galItems = pendingGalleryDelete;
                pendingGalleryDelete = null;
                if (granted) {
                    startGalleryDelete(galItems);
                } else {
                    toast("需要存储权限才能删除");
                }
            } else if (pendingDeleteAfterPerm) {
                pendingDeleteAfterPerm = false;
                if (granted) {
                    performDelete();
                } else {
                    toast("需要存储权限才能删除");
                }
            } else if (pendingMoveCtx != null) {
                MoveContext ctx = pendingMoveCtx;
                pendingMoveCtx = null;
                operationInProgress = false;
                if (granted) {
                    startMove(ctx, false);
                } else {
                    toast("需要存储权限才能移动文件");
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Loading library, albums, filtering
    // ------------------------------------------------------------------

    private void startLoad() {
        if (loading) return;
        loading = true;
        loaded = false;
        hideSnackbar(false);
        if (trashSheet.isOpen()) trashSheet.dismiss();
        showLoadingState();
        repository.queryMedia(items -> {
            loading = false;
            loaded = true;
            if (isFinishing() || isDestroyed()) return;
            allMedia.clear();
            allMedia.addAll(items);
            pending.clear();
            movedCount = 0;
            deletedCount = 0;
            lastUndo = null;
            pendingMoveCtx = null;
            operationInProgress = false;
            deletingInProgress = false;
            pendingDeleteAfterPerm = false;
            deck.pausePlayback();
            rebuildDeckList();
            rebuildAlbums();
            deck.setData(deckItems, 0);
            albumStrip.setData(albums, currentBucketName(), repository);
            updateTrashBadge(false);
            refreshGallery();
            refreshSettings();
            if (allMedia.isEmpty()) {
                updateHeader(false);
                showEmptyState();
            } else {
                hideState();
                updateAllUi(false);
                if (!prefs.getBoolean(KEY_GUIDE_SEEN, false) && !guideOverlay.isOpen()) {
                    mainHandler.postDelayed(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (!loaded || allMedia.isEmpty() || trashSheet.isOpen() || guideOverlay.isOpen() || viewer.isOpen()) return;
                        showGuide();
                    }, 420);
                }
            }
        });
    }

    private void refreshGallery() {
        refreshGallery(true);
    }

    private void refreshGallery(boolean keepScroll) {
        if (galleryView == null) return;
        List<MediaItem> data = new ArrayList<>();
        boolean albumMode = false;
        if (galleryFilter == GAL_UNSORTED) {
            for (MediaItem m : allMedia) {
                if (!StorageLayout.isOrganized(m)) data.add(m);
            }
        } else if (galleryFilter == GAL_SORTED) {
            albumMode = true;
            Map<String, List<MediaItem>> byAlbum = new LinkedHashMap<>();
            for (MediaItem m : allMedia) {
                String album = StorageLayout.albumOf(m);
                if (album == null) continue;
                List<MediaItem> b = byAlbum.get(album);
                if (b == null) {
                    b = new ArrayList<>();
                    byAlbum.put(album, b);
                }
                b.add(m);
            }
            // 先按相册栏中的顺序输出，再兜底输出不在相册栏里的同目录内容
            for (AlbumInfo a : albums) {
                List<MediaItem> b = byAlbum.remove(a.name);
                if (b != null) data.addAll(b);
            }
            for (List<MediaItem> b : byAlbum.values()) data.addAll(b);
        } else {
            data.addAll(allMedia);
        }
        galleryView.setData(data, keepScroll, albumMode);

        if (gallerySubtitle != null) {
            if (galleryFilter == GAL_UNSORTED) {
                gallerySubtitle.setText(data.isEmpty() ? "未整理分类" : "未整理 " + data.size() + " 项 · 尚未归入相册");
                galleryView.setEmptyState("没有未整理的图片和视频",
                        "所有内容都已归入 DCIM/极速整理 下的相册");
            } else if (galleryFilter == GAL_SORTED) {
                gallerySubtitle.setText(data.isEmpty() ? "已整理分类" : "已整理 " + data.size() + " 项 · 按相册分类");
                galleryView.setEmptyState("还没有已整理的内容",
                        "在整理页点击下方相册归档后，会按相册显示在这里");
            } else {
                galleryView.setEmptyState("还没有照片和视频", "授权并保存一些图片或视频后，会按时间出现在这里");
                gallerySubtitle.setText(allMedia.isEmpty()
                        ? "按时间浏览全部照片和视频"
                        : "共 " + allMedia.size() + " 项 · 按时间分类");
            }
        }
    }

    private void updateGalleryPills() {
        for (int i = 0; i < galleryPills.length; i++) {
            TextView p = galleryPills[i];
            if (p == null) continue;
            boolean sel = i == galleryFilter;
            p.setTextColor(sel ? 0xFFFFFFFF : Ui.TEXT2);
            p.setTypeface(sel ? Ui.MEDIUM : Ui.REGULAR);
            p.setBackground(Ui.round(sel ? Ui.PRIMARY : Ui.PILL_BG, 100, this));
        }
    }

    private void setGalleryFilter(int mode) {
        if (mode == galleryFilter) return;
        if (galleryView != null && galleryView.isSelecting()) galleryView.exitSelection();
        galleryFilter = mode;
        updateGalleryPills();
        refreshGallery(false);
    }

    private void refreshSettings() {
        if (settingsView == null) return;
        settingsView.setState(hasAllFilesAccess(), hasMediaPermission(), MoveLog.isEnabled(this),
                MoveLog.count(this), allMedia.size(), StorageLayout.rootAbsolutePath(), appVersion);
    }

    private void rebuildDeckList() {
        deckItems.clear();
        for (MediaItem it : allMedia) {
            if (StorageLayout.isOrganized(it)) continue;
            if (pendingContains(it)) continue;
            if (filterMode == FILTER_IMAGE && it.isVideo) continue;
            if (filterMode == FILTER_VIDEO && !it.isVideo) continue;
            deckItems.add(it);
        }
    }

    private boolean pendingContains(MediaItem it) {
        for (PendingEntry p : pending) {
            if (p.item == it) return true;
        }
        return false;
    }

    private boolean hasUnfilteredOrganizable() {
        for (MediaItem it : allMedia) {
            if (StorageLayout.isOrganized(it)) continue;
            if (pendingContains(it)) continue;
            return true;
        }
        return false;
    }

    private MediaItem currentDeckItem() {
        if (deckItems.isEmpty()) return null;
        int idx = Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
        return deckItems.get(idx);
    }

    /**
     * Albums are exactly the sub folders that currently exist under DCIM/极速整理 plus any folder
     * that still owns media according to MediaStore. Nothing is invented from old preferences:
     * a fresh install (or an emptied folder) means zero albums. The saved order only decides how
     * the existing folders are arranged left to right; new folders are appended on the right.
     */
    private void rebuildAlbums() {
        File rootDir = StorageLayout.rootDir();
        List<String> onDisk = new ArrayList<>();
        final Map<String, Long> modMap = new HashMap<>();
        // Trust the directory listing when we can actually read it (even if it is empty);
        // only fall back to MediaStore-derived names when raw listing is unavailable.
        boolean listed = !rootDir.exists();
        try {
            if (rootDir.exists() && rootDir.canRead()) {
                File[] fs = rootDir.listFiles();
                if (fs != null) {
                    listed = true;
                    for (File f : fs) {
                        if (f.isDirectory() && !f.getName().startsWith(".")) {
                            onDisk.add(f.getName());
                            modMap.put(f.getName(), f.lastModified());
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        java.util.LinkedHashSet<String> fromMedia = new java.util.LinkedHashSet<>();
        for (MediaItem it : allMedia) {
            String album = StorageLayout.albumOf(it);
            if (album != null && !album.isEmpty()) fromMedia.add(album);
        }

        java.util.LinkedHashSet<String> exists = new java.util.LinkedHashSet<>();
        if (listed) exists.addAll(onDisk);
        else exists.addAll(fromMedia);

        List<String> ordered = new ArrayList<>();
        for (String n : customAlbumNames) {
            if (exists.contains(n) && !ordered.contains(n)) ordered.add(n);
        }
        List<String> unknown = new ArrayList<>();
        for (String n : exists) {
            if (!ordered.contains(n)) unknown.add(n);
        }
        Collections.sort(unknown, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                Long la = modMap.get(a);
                Long lb = modMap.get(b);
                long va = la == null ? 0L : la;
                long vb = lb == null ? 0L : lb;
                int c = Long.compare(va, vb);
                return c != 0 ? c : a.compareToIgnoreCase(b);
            }
        });
        ordered.addAll(unknown);

        if (!ordered.equals(customAlbumNames)) {
            customAlbumNames.clear();
            customAlbumNames.addAll(ordered);
            saveCustomAlbumNames();
        }

        Map<String, AlbumInfo> map = new LinkedHashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            AlbumInfo a = new AlbumInfo(ordered.get(i));
            a.custom = true;
            a.customOrder = i;
            map.put(a.name, a);
        }
        for (MediaItem it : allMedia) {
            String album = StorageLayout.albumOf(it);
            if (album == null || album.isEmpty()) continue;
            AlbumInfo a = map.get(album);
            if (a == null) continue;
            a.count++;
            if (a.cover == null) a.cover = it;
            if (a.covers.size() < 3) a.covers.add(it);
            if (a.primaryPath == null && it.relativePath != null && !it.relativePath.isEmpty()) {
                a.primaryPath = it.relativePath;
            }
        }
        albums.clear();
        albums.addAll(map.values());
    }

    /** Creates a new album folder (appended on the right) and refreshes the strip. */
    private boolean ensureCustomAlbum(String name) {
        if (name == null || name.isEmpty()) return false;
        boolean added = false;
        if (!customAlbumNames.contains(name)) {
            customAlbumNames.add(name);
            saveCustomAlbumNames();
            added = true;
        }
        File d = StorageLayout.albumDir(name);
        boolean ok = d.exists() || d.mkdirs() || d.exists();
        if (ok) {
            rebuildAlbums();
        } else if (added) {
            customAlbumNames.remove(name);
            saveCustomAlbumNames();
        }
        if (added && ok) {
            albumStrip.setData(albums, currentBucketName(), repository);
        }
        return ok;
    }

    /** Re-reads album folders from disk whenever the app comes back to the foreground. */
    private void syncAlbumsFromDisk() {
        if (!loaded || loading || operationInProgress || deletingInProgress) return;
        List<String> before = new ArrayList<>();
        for (AlbumInfo a : albums) before.add(a.name + ":" + a.count);
        rebuildAlbums();
        List<String> after = new ArrayList<>();
        for (AlbumInfo a : albums) after.add(a.name + ":" + a.count);
        if (!before.equals(after)) {
            albumStrip.setData(albums, currentBucketName(), repository);
            if (galleryFilter == GAL_SORTED) refreshGallery();
        }
    }

    private void onAlbumsReordered(final List<String> names) {
        if (names == null || names.isEmpty()) return;
        mainHandler.post(() -> {
            customAlbumNames.clear();
            customAlbumNames.addAll(names);
            saveCustomAlbumNames();
            rebuildAlbums();
            albumStrip.setData(albums, currentBucketName(), repository);
            if (galleryFilter == GAL_SORTED) refreshGallery();
            MoveLog.add(this, "相册", "调整相册顺序：" + TextUtils.join("、", names));
        });
    }

    private String currentBucketName() {
        MediaItem cur = currentDeckItem();
        return cur == null ? null : cur.bucketName;
    }

    private void updateAllUi(boolean animateHeader) {
        updateHeader(animateHeader);
        updateTrashBadge(false);
        updateDeckEmpty();
        albumStrip.setCurrentBucket(currentBucketName());
    }

    private void updateHeader(boolean animateProgress) {
        int completed = movedCount + deletedCount;
        int total = completed + deckItems.size() + pending.size();
        float progress = total == 0 ? 0f : completed / (float) total;
        progressBar.setProgress(progress, animateProgress);

        if (deckItems.isEmpty()) {
            if (total == 0) {
                subtitleView.setText("暂无可整理的内容");
            } else if (completed == 0 && !pending.isEmpty()) {
                subtitleView.setText("待删除 " + pending.size() + " 项 · 等待确认");
            } else {
                subtitleView.setText("全部整理完成 · 已整理 " + completed + " 项");
            }
        } else {
            int idx = Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
            String text = "第 " + (idx + 1) + " / " + deckItems.size() + " 项";
            if (filterMode != FILTER_ALL) text = filterLabelText() + " · " + text;
            if (completed > 0) text += " · 已整理 " + completed + " 项";
            subtitleView.setText(text);
        }
    }

    private void updateTrashBadge(boolean animate) {
        int n = pending.size();
        boolean has = n > 0;
        trashBadge.setVisibility(has ? View.VISIBLE : View.GONE);
        trashIcon.setColorFilter(has ? Ui.DANGER : Ui.TEXT2);
        trashButton.setBackground(Ui.circleStroke(has ? 0xFFFFF3F4 : Ui.SURFACE,
                has ? 0xFFFFD3D7 : Ui.STROKE, has ? 1.2f : 1f, this));
        if (has) {
            trashBadge.setText(n > 99 ? "99+" : String.valueOf(n));
            trashBadge.animate().cancel();
            if (animate) {
                trashBadge.setScaleX(0.55f);
                trashBadge.setScaleY(0.55f);
                trashBadge.animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new OvershootInterpolator(2.4f)).start();
                trashButton.animate().cancel();
                trashButton.setScaleX(1.12f);
                trashButton.setScaleY(1.12f);
                trashButton.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(Ui.EASE_OUT).start();
            } else {
                trashBadge.setScaleX(1f);
                trashBadge.setScaleY(1f);
                trashButton.setScaleX(1f);
                trashButton.setScaleY(1f);
            }
        }
    }

    private void updateDeckEmpty() {
        if (deckEmpty == null) return;
        boolean empty = loaded && deckItems.isEmpty();
        deckEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (!empty) return;
        int completed = movedCount + deletedCount;
        boolean unfiltered = hasUnfilteredOrganizable();
        if (completed == 0 && !pending.isEmpty() && !unfiltered) {
            deckEmptyTitle.setText("都放进待删除列表了");
            deckEmptySub.setText("确认删除后，它们才会从本机永久移除");
            deckEmptyPrimary.setText("查看待删除");
            deckEmptyPrimary.setOnClickListener(v -> openTrashSheet());
            deckEmptyLink.setVisibility(View.GONE);
        } else if (unfiltered) {
            deckEmptyTitle.setText("没有符合筛选的内容");
            deckEmptySub.setText("当前只看「" + filterLabelText() + "」，切换筛选可继续整理其他内容");
            deckEmptyPrimary.setText("显示全部");
            deckEmptyPrimary.setOnClickListener(v -> setFilterMode(FILTER_ALL));
            deckEmptyLink.setVisibility(View.GONE);
        } else {
            deckEmptyTitle.setText("全部整理完成！");
            if (pending.isEmpty()) {
                deckEmptySub.setText("已处理 " + completed + " 项，回忆各归其位");
            } else {
                deckEmptySub.setText("已处理 " + completed + " 项，还有 " + pending.size() + " 项待确认删除");
            }
            deckEmptyPrimary.setText("重新扫描本地相册");
            deckEmptyPrimary.setOnClickListener(v -> startLoad());
            deckEmptyLink.setVisibility(pending.isEmpty() ? View.GONE : View.VISIBLE);
            deckEmptyLink.setText("查看待删除 (" + pending.size() + ")");
        }
    }

    // ------------------------------------------------------------------
    // Viewer launcher
    // ------------------------------------------------------------------

    private void openViewer(List<MediaItem> list, int index) {
        if (list == null || list.isEmpty()) return;
        if (guideOverlay.isOpen()) guideOverlay.hide();
        if (trashSheet.isOpen()) trashSheet.dismiss();
        hideSnackbar(false);
        deck.pausePlayback();
        setViewerChrome(true);
        viewer.show(list, index, repository, new ViewerOverlay.Listener() {
            @Override
            public void onClosed() {
                setViewerChrome(false);
            }
        });
    }

    /** Starts full-screen playback from an organizer card; pausing collapses back to the card. */
    private void openFullscreenVideo(MediaItem item) {
        if (item == null || !item.isVideo) return;
        if (guideOverlay.isOpen()) guideOverlay.hide();
        if (trashSheet.isOpen()) trashSheet.dismiss();
        hideSnackbar(false);
        deck.pausePlayback();
        boolean muted = deck.getCurrentCardMuted();
        setViewerChrome(true);
        viewer.show(Collections.singletonList(item), 0, repository, new ViewerOverlay.Listener() {
            @Override
            public void onClosed() {
                setViewerChrome(false);
            }
        }, true, true, muted);
    }

    private void onGalleryItemClick(MediaItem item) {
        if (item == null) return;
        List<MediaItem> source = galleryView == null ? allMedia : new ArrayList<>(galleryView.getData());
        if (item.isVideo) {
            // Videos open paused and swipe through the gallery order (previous / next item).
            int at = -1;
            for (int i = 0; i < source.size(); i++) {
                if (source.get(i) == item) { at = i; break; }
            }
            if (at < 0) {
                openViewer(Collections.singletonList(item), 0);
            } else {
                openViewer(source, at);
            }
            return;
        }
        // Swipe through the photos of the gallery section currently on screen.
        List<MediaItem> images = new ArrayList<>();
        int idx = 0;
        for (MediaItem m : source) {
            if (m.isVideo) continue;
            if (m == item) idx = images.size();
            images.add(m);
        }
        if (images.isEmpty()) return;
        if (idx >= images.size()) idx = images.size() - 1;
        openViewer(images, idx);
    }

    // ------------------------------------------------------------------
    // Gallery multi-select actions
    // ------------------------------------------------------------------

    private void onGallerySelectionChanged(int count) {
        boolean active = count > 0 && galleryView != null && galleryView.isSelecting();
        if (galleryHead != null) galleryHead.setVisibility(active ? GONE : VISIBLE);
        if (galleryPillRow != null) galleryPillRow.setVisibility(active ? GONE : VISIBLE);
        if (gallerySelectBar != null) gallerySelectBar.setVisibility(active ? VISIBLE : GONE);
        if (galleryActionBar != null) galleryActionBar.setVisibility(active ? VISIBLE : GONE);
        if (gallerySelectCount != null) gallerySelectCount.setText("已选 " + count + " 项");
        if (gallerySelectAllBtn != null && galleryView != null) {
            int total = galleryView.getData() == null ? 0 : galleryView.getData().size();
            gallerySelectAllBtn.setText(total > 0 && count >= total ? "取消全选" : "全选");
        }
    }

    private void onGallerySelectAllClicked() {
        if (galleryView == null) return;
        int total = galleryView.getData() == null ? 0 : galleryView.getData().size();
        if (total == 0) return;
        if (galleryView.getSelectedCount() >= total) galleryView.exitSelection();
        else galleryView.selectAll();
    }

    private void onGalleryDelete() {
        if (galleryView == null || !galleryView.isSelecting()) return;
        final List<MediaItem> chosen = galleryView.getSelectedItems();
        if (chosen.isEmpty()) return;
        activeDialog = Dialogs.confirmDelete(this, chosen.size(), new Dialogs.OnConfirm() {
            @Override
            public void onConfirm() {
                activeDialog = null;
                if (galleryView != null) galleryView.exitSelection();
                startGalleryDelete(chosen);
            }
        });
        activeDialog.setOnDismissListener(d -> activeDialog = null);
    }

    private void onGalleryMoveToAlbum() {
        if (galleryView == null || !galleryView.isSelecting()) return;
        final List<MediaItem> chosen = galleryView.getSelectedItems();
        if (chosen.isEmpty()) return;
        if (albums.isEmpty()) {
            toast("还没有相册，请先在整理页新建相册");
            return;
        }
        activeDialog = Dialogs.pickAlbum(this, new ArrayList<>(albums), repository, chosen.size(), new Dialogs.OnAlbumPicked() {
            @Override
            public void onPicked(String albumName) {
                activeDialog = null;
                if (galleryView != null) galleryView.exitSelection();
                startBatchMove(chosen, true, albumName);
            }
        });
        activeDialog.setOnDismissListener(d -> activeDialog = null);
    }

    private void onGalleryMoveBack() {
        if (galleryView == null || !galleryView.isSelecting()) return;
        final List<MediaItem> chosen = galleryView.getSelectedItems();
        if (chosen.isEmpty()) return;
        galleryView.exitSelection();
        startBatchMove(chosen, false, null);
    }

    private void startGalleryDelete(final List<MediaItem> items) {
        if (items == null || items.isEmpty()) return;
        if (deletingInProgress || operationInProgress) return;
        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingGalleryDelete = new ArrayList<>(items);
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM_WRITE_ACTION);
            return;
        }
        deletingInProgress = true;
        operationInProgress = true;
        deck.pausePlayback();
        hideSnackbar(false);
        if (hasAllFilesAccess() || Build.VERSION.SDK_INT <= 29) {
            final List<MediaItem> snapshot = new ArrayList<>(items);
            moveExecutor.execute(() -> {
                List<MediaItem> ok = new ArrayList<>();
                for (MediaItem it : snapshot) {
                    boolean gone = false;
                    try {
                        gone = getContentResolver().delete(it.uri, null, null) > 0;
                    } catch (Throwable ignored) {}
                    if (!gone && it.absolutePath != null && !it.absolutePath.isEmpty()) {
                        try {
                            File f = new File(it.absolutePath);
                            if (!f.exists() || f.delete()) gone = true;
                        } catch (Throwable ignored) {}
                    }
                    if (gone) ok.add(it);
                }
                final List<MediaItem> out = ok;
                final int failed = snapshot.size() - out.size();
                mainHandler.post(() -> finishGalleryDelete(out, failed));
            });
            return;
        }
        try {
            List<Uri> uris = new ArrayList<>();
            for (MediaItem it : items) uris.add(it.uri);
            galleryDeleteSnapshot = new ArrayList<>(items);
            PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), uris);
            startIntentSenderForResult(pi.getIntentSender(), REQ_GAL_DELETE, null, 0, 0, 0);
        } catch (Throwable t) {
            deletingInProgress = false;
            operationInProgress = false;
            galleryDeleteSnapshot = null;
            toast("无法发起删除，请重试");
        }
    }

    private void finishGalleryDelete(List<MediaItem> deleted, int failed) {
        deletingInProgress = false;
        operationInProgress = false;
        if (deleted == null || deleted.isEmpty()) {
            toast(failed > 0 ? "未能删除所选内容" : "已取消删除");
            return;
        }
        StringBuilder names = new StringBuilder();
        int shown = 0;
        for (MediaItem it : deleted) {
            allMedia.remove(it);
            for (int i = pending.size() - 1; i >= 0; i--) {
                if (pending.get(i).item == it) pending.remove(i);
            }
            if (shown < 3) {
                if (shown > 0) names.append("、");
                names.append(it.displayName);
                shown++;
            }
        }
        if (deleted.size() > 3) names.append(" 等");
        MoveLog.add(this, "删除", deleted.size() + " 项：" + names);
        rebuildDeckList();
        int di = deckItems.isEmpty() ? 0 : Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
        deck.setData(deckItems, di);
        rebuildAlbums();
        albumStrip.setData(albums, currentBucketName(), repository);
        updateTrashBadge(false);
        updateAllUi(true);
        refreshGallery();
        refreshSettings();
        if (galleryView != null && galleryView.isSelecting()) galleryView.exitSelection();
        toast(failed > 0 ? "已删除 " + deleted.size() + " 项，" + failed + " 项未能删除"
                : "已删除 " + deleted.size() + " 项");
    }

    private static class BatchMoveResult {
        MediaItem item;
        String newName;
        boolean moved;
    }

    /**
     * Moves several selected items into an album folder (toAlbum=true) or back into the shared
     * DCIM/极速整理未整理 folder (toAlbum=false, only for currently organized items).
     */
    private void startBatchMove(final List<MediaItem> targets, final boolean toAlbum, final String albumName) {
        if (targets == null || targets.isEmpty()) return;
        if (operationInProgress || deletingInProgress || loading) return;
        final String toRel = toAlbum ? StorageLayout.albumRel(albumName) : StorageLayout.UNSORTED_REL;
        final String toBucket = toAlbum ? albumName : StorageLayout.UNSORTED_NAME;
        final List<MediaItem> items = new ArrayList<>();
        for (MediaItem it : targets) {
            if (toAlbum) {
                if (albumName.equals(StorageLayout.albumOf(it))) continue;
                items.add(it);
            } else {
                if (!StorageLayout.isOrganized(it)) continue;
                items.add(it);
            }
        }
        if (items.isEmpty()) {
            toast(toAlbum ? "所选内容已经在这个相册里了" : "所选内容都还未整理");
            return;
        }
        operationInProgress = true;
        deck.pausePlayback();
        hideSnackbar(false);
        moveExecutor.execute(() -> {
            List<BatchMoveResult> results = new ArrayList<>();
            for (MediaItem it : items) {
                BatchMoveResult r = new BatchMoveResult();
                r.item = it;
                boolean ok = false;
                String newName = it.displayName == null ? "" : it.displayName;
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        String unique = uniqueDisplayNameInDir(it, toRel);
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, toRel);
                        if (!unique.equals(it.displayName)) {
                            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, unique);
                        }
                        ok = getContentResolver().update(it.uri, cv, null, null) > 0;
                        if (ok) newName = unique;
                    } else {
                        LegacyResult lr = legacyMove(it, toRel);
                        newName = lr.displayName;
                        ok = true;
                    }
                } catch (Throwable ignored) {}
                r.moved = ok;
                if (ok) r.newName = newName;
                results.add(r);
            }
            final List<BatchMoveResult> out = results;
            mainHandler.post(() -> finishBatchMove(out, toAlbum, albumName, toBucket, toRel));
        });
    }

    private void finishBatchMove(List<BatchMoveResult> results, boolean toAlbum, String albumName,
                                 String toBucket, String toRel) {
        operationInProgress = false;
        int moved = 0;
        int failed = 0;
        StringBuilder names = new StringBuilder();
        for (BatchMoveResult r : results) {
            if (!r.moved) {
                failed++;
                continue;
            }
            MediaItem it = r.item;
            if (r.newName != null && !r.newName.isEmpty()) it.displayName = r.newName;
            it.relativePath = MediaRepository.normalizeDir(toRel);
            it.bucketName = toBucket == null ? "" : toBucket;
            it.absolutePath = StorageLayout.absoluteIn(toRel, it.displayName);
            for (int i = pending.size() - 1; i >= 0; i--) {
                if (pending.get(i).item == it) pending.remove(i);
            }
            moved++;
            if (moved <= 3) {
                if (moved > 1) names.append("、");
                names.append(it.displayName);
            }
        }
        if (moved > 3) names.append(" 等");
        if (moved > 0) {
            if (toAlbum) {
                MoveLog.add(this, "整理", moved + " 项：" + names + " → 相册「" + albumName + "」（" + toRel + "）");
            } else {
                MoveLog.add(this, "移回", moved + " 项：" + names + " → " + toRel);
            }
        }
        rebuildDeckList();
        int di = deckItems.isEmpty() ? 0 : Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
        deck.setData(deckItems, di);
        rebuildAlbums();
        albumStrip.setData(albums, currentBucketName(), repository);
        updateAllUi(true);
        refreshGallery();
        refreshSettings();
        if (failed == 0 && moved > 0) {
            if (toAlbum) toast("已把 " + moved + " 项整理到「" + albumName + "」");
            else toast("已把 " + moved + " 项移回「" + StorageLayout.UNSORTED_NAME + "」");
        } else if (moved > 0) {
            toast("已移动 " + moved + " 项，" + failed + " 项未能移动（可在设置中开启所有文件访问权限）");
        } else {
            toast("移动失败，请在设置中开启「所有文件访问权限」后重试");
        }
    }

    /** File info dialog opened from the semi-transparent button on a photo card. */
    private void showCardInfo(MediaItem item) {
        if (item == null) return;
        activeDialog = Dialogs.fileInfo(this, item, item.width, item.height);
        activeDialog.setOnDismissListener(d -> activeDialog = null);
    }

    // ------------------------------------------------------------------
    // Guide & snackbar
    // ------------------------------------------------------------------

    private void showGuide() {
        prefs.edit().putBoolean(KEY_GUIDE_SEEN, true).apply();
        guideOverlay.show(new GuideOverlayView.Listener() {
            @Override
            public void onStart() {
                // The guide is purely instructional.
            }
        });
    }

    private void showSnackbar(String message, String actionLabel, Runnable action, long durationMs) {
        if (snackbar == null) return;
        final int gen = ++snackGeneration;
        if (snackHideRunnable != null) mainHandler.removeCallbacks(snackHideRunnable);
        snackText.setText(message);
        snackActionRunnable = action;
        if (actionLabel != null && action != null) {
            snackAction.setText(actionLabel);
            snackAction.setVisibility(View.VISIBLE);
        } else {
            snackAction.setVisibility(View.GONE);
        }
        if (newAlbumBtn != null) {
            newAlbumBtn.animate().cancel();
            newAlbumBtn.setVisibility(View.INVISIBLE);
        }
        snackbar.animate().cancel();
        snackbar.setVisibility(View.VISIBLE);
        snackbar.setAlpha(0f);
        snackbar.setTranslationY(dp(6));
        snackbar.animate().alpha(1f).translationY(0f).setDuration(200)
                .setInterpolator(Ui.EASE_OUT).start();
        snackHideRunnable = () -> {
            if (gen == snackGeneration) hideSnackbar(true);
        };
        mainHandler.postDelayed(snackHideRunnable, durationMs);
    }

    private void hideSnackbar(boolean animate) {
        if (snackbar == null) return;
        final int myGen = ++snackGeneration;
        snackActionRunnable = null;
        if (snackHideRunnable != null) {
            mainHandler.removeCallbacks(snackHideRunnable);
            snackHideRunnable = null;
        }
        if (!animate || snackbar.getVisibility() != View.VISIBLE) {
            snackbar.animate().cancel();
            snackbar.setVisibility(View.GONE);
            if (newAlbumBtn != null) {
                newAlbumBtn.animate().cancel();
                newAlbumBtn.setVisibility(View.VISIBLE);
            }
            return;
        }
        snackbar.animate().cancel();
        snackbar.animate().alpha(0f).translationY(dp(8)).setDuration(150)
                .withEndAction(() -> {
                    if (myGen == snackGeneration) {
                        snackbar.setVisibility(View.GONE);
                        if (newAlbumBtn != null) {
                            newAlbumBtn.animate().cancel();
                            newAlbumBtn.setVisibility(View.VISIBLE);
                        }
                    }
                }).start();
    }

    // ------------------------------------------------------------------
    // Swipe-up delete tray
    // ------------------------------------------------------------------

    private void handleSwipedUp(MediaItem item, int oldIndex) {
        if (oldIndex >= 0 && oldIndex < deckItems.size() && deckItems.get(oldIndex) == item) {
            deckItems.remove(oldIndex);
        } else {
            deckItems.remove(item);
        }
        pending.add(new PendingEntry(item, oldIndex));
        updateTrashBadge(true);
        updateDeckEmpty();
        updateHeader(false);
        hideSnackbar(false);
        showSnackbar("已放入待删除", "查看", this::openTrashSheet, 2800);
    }

    private final TrashSheetView.Listener trashListener = new TrashSheetView.Listener() {
        @Override
        public void onRemoveOne(PendingEntry entry) {
            if (!pending.remove(entry)) return;
            MediaItem current = currentDeckItem();
            rebuildDeckList();
            int newIndex = 0;
            if (current != null) {
                int ci = deckItems.indexOf(current);
                if (ci >= 0) newIndex = ci;
            } else {
                newIndex = Math.max(0, Math.min(entry.originalIndex, Math.max(0, deckItems.size() - 1)));
            }
            deck.setData(deckItems, newIndex);
            trashSheet.update(pending);
            updateAllUi(false);
            toast("已移回待整理");
        }

        @Override
        public void onRestoreAll() {
            if (pending.isEmpty()) return;
            MediaItem current = currentDeckItem();
            pending.clear();
            rebuildDeckList();
            int newIndex = 0;
            if (current != null) {
                int idx = deckItems.indexOf(current);
                if (idx >= 0) newIndex = idx;
            }
            deck.setData(deckItems, newIndex);
            trashSheet.dismiss();
            updateAllUi(false);
            showSnackbar("已全部恢复", null, null, 2200);
        }

        @Override
        public void onDeleteClicked() {
            if (pending.isEmpty() || deletingInProgress) return;
            final int count = pending.size();
            activeDialog = Dialogs.confirmDelete(MainActivity.this, count, new Dialogs.OnConfirm() {
                @Override
                public void onConfirm() {
                    activeDialog = null;
                    performDelete();
                }
            });
            activeDialog.setOnDismissListener(d -> activeDialog = null);
        }

        @Override
        public void onDismissed() {
            // No-op; deck remains interactive underneath.
        }
    };

    private void openTrashSheet() {
        if (!loaded || loading) return;
        hideSnackbar(false);
        trashSheet.show(new ArrayList<>(pending), repository, trashListener);
    }

    private void performDelete() {
        if (deletingInProgress) return;
        if (pending.isEmpty()) return;
        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingDeleteAfterPerm = true;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM_WRITE_ACTION);
            return;
        }
        deletingInProgress = true;
        operationInProgress = true;
        deck.pausePlayback();

        // With All Files Access we can delete silently right after the app-level confirmation.
        if (hasAllFilesAccess()) {
            final List<PendingEntry> snapshot = new ArrayList<>(pending);
            moveExecutor.execute(() -> {
                List<PendingEntry> ok = new ArrayList<>();
                for (PendingEntry e : snapshot) {
                    boolean gone = false;
                    try {
                        int rows = getContentResolver().delete(e.item.uri, null, null);
                        gone = rows > 0;
                    } catch (Throwable ignored) {}
                    if (!gone && e.item.absolutePath != null && !e.item.absolutePath.isEmpty()) {
                        try {
                            File f = new File(e.item.absolutePath);
                            if (!f.exists() || f.delete()) gone = true;
                        } catch (Throwable ignored) {}
                    }
                    if (gone) ok.add(e);
                }
                final List<PendingEntry> out = ok;
                final int failed = snapshot.size() - out.size();
                mainHandler.post(() -> finishDelete(out, failed));
            });
            return;
        }

        if (Build.VERSION.SDK_INT >= 30) {
            deleteAllSnapshot = new ArrayList<>(pending);
            List<Uri> uris = new ArrayList<>();
            for (PendingEntry e : deleteAllSnapshot) uris.add(e.item.uri);
            try {
                PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), uris);
                startIntentSenderForResult(pi.getIntentSender(), REQ_DELETE, null, 0, 0, 0);
            } catch (Throwable t) {
                deletingInProgress = false;
                operationInProgress = false;
                toast("无法发起删除，请重试");
            }
        } else if (Build.VERSION.SDK_INT == 29) {
            deleteQueue = new ArrayList<>(pending);
            deleteQueueIndex = 0;
            deleteSuccesses = new ArrayList<>();
            compatCurrent = null;
            processDeleteQueue();
        } else {
            legacyDelete(new ArrayList<>(pending));
        }
    }

    private void processDeleteQueue() {
        while (deleteQueueIndex < deleteQueue.size()) {
            PendingEntry entry = deleteQueue.get(deleteQueueIndex);
            try {
                int rows = getContentResolver().delete(entry.item.uri, null, null);
                if (rows > 0) deleteSuccesses.add(entry);
                deleteQueueIndex++;
            } catch (android.app.RecoverableSecurityException rse) {
                compatCurrent = entry;
                try {
                    IntentSender sender = rse.getUserAction().getActionIntent().getIntentSender();
                    startIntentSenderForResult(sender, REQ_DELETE_COMPAT, null, 0, 0, 0);
                } catch (Throwable t) {
                    deleteQueueIndex++;
                }
                return;
            } catch (Throwable t) {
                deleteQueueIndex++;
            }
        }
        List<PendingEntry> success = new ArrayList<>(deleteSuccesses);
        int failed = deleteQueue.size() - success.size();
        clearDeleteQueueState();
        finishDelete(success, failed);
    }

    private void clearDeleteQueueState() {
        deleteQueue = null;
        deleteQueueIndex = 0;
        deleteSuccesses = null;
        compatCurrent = null;
    }

    private void legacyDelete(List<PendingEntry> snapshot) {
        moveExecutor.execute(() -> {
            List<PendingEntry> success = new ArrayList<>();
            for (PendingEntry e : snapshot) {
                try {
                    int rows = getContentResolver().delete(e.item.uri, null, null);
                    boolean gone = rows > 0;
                    if (!gone && e.item.absolutePath != null && !e.item.absolutePath.isEmpty()) {
                        File f = new File(e.item.absolutePath);
                        if (!f.exists() || f.delete()) gone = true;
                    }
                    if (gone) success.add(e);
                } catch (Throwable ignored) {}
            }
            final List<PendingEntry> out = success;
            final int failed = snapshot.size() - out.size();
            mainHandler.post(() -> finishDelete(out, failed));
        });
    }

    private void finishDelete(List<PendingEntry> deleted, int failedCount) {
        deletingInProgress = false;
        operationInProgress = false;
        if (deleted == null || deleted.isEmpty()) {
            toast(failedCount > 0 ? "未能删除所选内容" : "已取消删除");
            return;
        }
        StringBuilder names = new StringBuilder();
        int shown = 0;
        for (PendingEntry e : deleted) {
            pending.remove(e);
            allMedia.remove(e.item);
            deletedCount++;
            if (shown < 3) {
                if (shown > 0) names.append("、");
                names.append(e.item.displayName);
                shown++;
            }
        }
        if (deleted.size() > 3) names.append(" 等");
        MoveLog.add(this, "删除", deleted.size() + " 项：" + names);
        rebuildDeckList();
        rebuildAlbums();
        int di = deckItems.isEmpty() ? 0 : Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
        deck.setData(deckItems, di);
        albumStrip.setData(albums, currentBucketName(), repository);
        updateAllUi(true);
        refreshGallery();
        refreshSettings();
        if (trashSheet.isOpen()) {
            if (pending.isEmpty()) {
                trashSheet.dismiss();
                showSnackbar("已删除 " + deleted.size() + " 项", null, null, 2600);
            } else {
                trashSheet.update(pending);
                toast("已删除 " + deleted.size() + " 项，" + pending.size() + " 项未删除");
            }
        }
    }

    // ------------------------------------------------------------------
    // Album taps, new album and undo
    // ------------------------------------------------------------------

    private void onAlbumTapped(AlbumInfo album) {
        if (operationInProgress || deletingInProgress || loading || deckItems.isEmpty()) return;
        if (trashSheet.isOpen() || guideOverlay.isOpen()) return;
        MediaItem current = currentDeckItem();
        if (current == null) return;
        if (!StorageLayout.albumDir(album.name).exists() && !ensureCustomAlbum(album.name)) {
            toast("相册文件夹不可用，请开启「所有文件访问权限」后重试");
            return;
        }
        MoveContext ctx = new MoveContext();
        ctx.item = current;
        ctx.fromRel = current.relativePath;
        ctx.fromBucket = current.bucketName;
        ctx.toRel = StorageLayout.albumRel(album.name);
        ctx.toBucket = album.name;
        ctx.originalIndex = Math.max(0, Math.min(deck.getIndex(), deckItems.size() - 1));
        ctx.undo = false;
        hideSnackbar(false);
        playArchiveAnimation(album.name);
        startMove(ctx, false);
    }

    /** "卡片归档": snapshots the current card and flies it into the tapped album cover. */
    private void playArchiveAnimation(String albumName) {
        if (deck == null || albumStrip == null || root == null) return;
        try {
            MediaCardView card = deck.getCurrentCardView();
            if (card == null || card.getWidth() <= 0 || card.getHeight() <= 0) return;
            albumStrip.scrollAlbumIntoView(albumName);
            View target = albumStrip.getAlbumCoverView(albumName);
            if (target == null || target.getWidth() <= 0) return;

            int w = card.getWidth();
            int h = card.getHeight();
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            card.draw(canvas);

            int[] loc = new int[2];
            card.getLocationInWindow(loc);
            int[] rloc = new int[2];
            root.getLocationInWindow(rloc);
            int x = loc[0] - rloc[0];
            int y = loc[1] - rloc[1];

            int[] tloc = new int[2];
            target.getLocationInWindow(tloc);
            float tcx = tloc[0] - rloc[0] + target.getWidth() / 2f;
            float tcy = tloc[1] - rloc[1] + target.getHeight() / 2f;

            final ImageView fly = new ImageView(this);
            fly.setImageBitmap(bmp);
            fly.setScaleType(ImageView.ScaleType.FIT_XY);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
            lp.leftMargin = x;
            lp.topMargin = y;
            fly.setElevation(dp(24));
            root.addView(fly, lp);

            float scale = Math.min(0.9f, Math.max(0.18f, Ui.dpF(this, 56f) / Math.max(1f, (float) w)));
            float dx = tcx - (x + w / 2f);
            float dy = tcy - (y + h / 2f);
            fly.animate()
                    .translationX(dx)
                    .translationY(dy)
                    .scaleX(scale)
                    .scaleY(scale)
                    .rotation(8f)
                    .alpha(0.2f)
                    .setDuration(360)
                    .setInterpolator(Ui.EASE_OUT)
                    .withEndAction(() -> {
                        root.removeView(fly);
                        try { bmp.recycle(); } catch (Throwable ignored) {}
                        albumStrip.playArchiveBounce(albumName);
                    }).start();
        } catch (Throwable ignored) {}
    }

    // ------------------------------------------------------------------
    // Album removal (long press)
    // ------------------------------------------------------------------

    private void onAlbumLongPressed(AlbumInfo album) {
        if (album == null) return;
        if (operationInProgress || deletingInProgress || loading) return;
        if (trashSheet.isOpen() || guideOverlay.isOpen() || viewer.isOpen()) return;
        activeDialog = Dialogs.confirmRemoveAlbum(this, album.name, album.count, new Dialogs.OnConfirm() {
            @Override
            public void onConfirm() {
                removeAlbum(album.name);
            }
        });
        activeDialog.setOnDismissListener(d -> activeDialog = null);
    }

    /**
     * Removes an album folder. Media inside is never deleted: every file is moved into the shared
     * DCIM/极速整理未整理/ folder, which makes it "unorganized" again so it returns to the deck.
     */
    private void removeAlbum(final String albumName) {
        if (operationInProgress || deletingInProgress || loading) return;
        operationInProgress = true;
        hideSnackbar(false);
        deck.pausePlayback();
        final List<MediaItem> snapshot = new ArrayList<>(allMedia);
        moveExecutor.execute(() -> {
            final File dir = StorageLayout.albumDir(albumName);
            final File unsorted = StorageLayout.unsortedDir();
            try {
                if (!unsorted.exists()) unsorted.mkdirs();
            } catch (Throwable ignored) {}

            List<MediaItem> movedItems = new ArrayList<>();
            List<String> movedNames = new ArrayList<>();
            int failed = 0;
            for (MediaItem it : snapshot) {
                if (!albumName.equals(StorageLayout.albumOf(it))) continue;
                String unique = uniqueDisplayNameInDir(it, StorageLayout.UNSORTED_REL);
                boolean ok = false;
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.MediaColumns.RELATIVE_PATH, StorageLayout.UNSORTED_REL);
                    if (!unique.equals(it.displayName)) {
                        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, unique);
                    }
                    int rows = getContentResolver().update(it.uri, cv, null, null);
                    ok = rows > 0;
                } catch (Throwable ignored) {}
                if (!ok) {
                    try {
                        File src = new File(dir, it.displayName == null ? "" : it.displayName);
                        if (src.exists() && src.isFile()) {
                            ok = src.renameTo(new File(unsorted, unique));
                        }
                    } catch (Throwable ignored) {}
                }
                if (ok) {
                    movedItems.add(it);
                    movedNames.add(unique);
                } else {
                    failed++;
                }
            }

            // Any leftover file in the folder that MediaStore did not know about.
            try {
                if (dir.exists() && dir.isDirectory()) {
                    File[] left = dir.listFiles();
                    if (left != null) {
                        for (File f : left) {
                            if (!f.isFile()) continue;
                            File dst = new File(unsorted, uniqueFileName(unsorted, f.getName()));
                            try { f.renameTo(dst); } catch (Throwable ignored) {}
                        }
                    }
                }
            } catch (Throwable ignored) {}

            boolean dirGone = !dir.exists();
            for (int attempt = 0; attempt < 4 && !dirGone; attempt++) {
                try {
                    File[] rest = dir.listFiles();
                    if (rest == null || rest.length == 0) {
                        if (dir.delete()) dirGone = true;
                    }
                } catch (Throwable ignored) {}
                if (!dirGone) {
                    try { Thread.sleep(80); } catch (InterruptedException ignored) {}
                }
            }
            dirGone = dirGone || !dir.exists();

            final List<MediaItem> finalMoved = movedItems;
            final List<String> finalNames = movedNames;
            final int failCount = failed;
            final boolean gone = dirGone;
            mainHandler.post(() -> onAlbumRemoved(albumName, finalMoved, finalNames, failCount, gone));
        });
    }

    private static String uniqueFileName(File dir, String name) {
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        String cand = name;
        int i = 1;
        while (new File(dir, cand).exists() && i < 1000) {
            cand = base + " (" + i + ")" + ext;
            i++;
        }
        return cand;
    }

    private void onAlbumRemoved(String albumName, List<MediaItem> movedItems, List<String> movedNames,
                                int failed, boolean dirGone) {
        operationInProgress = false;
        int n = movedItems == null ? 0 : movedItems.size();
        for (int i = 0; i < n; i++) {
            MediaItem it = movedItems.get(i);
            String nm = movedNames.get(i);
            it.displayName = nm;
            it.relativePath = StorageLayout.UNSORTED_REL;
            it.bucketName = StorageLayout.UNSORTED_NAME;
            it.absolutePath = StorageLayout.absoluteIn(StorageLayout.UNSORTED_REL, nm);
        }
        if (dirGone) {
            customAlbumNames.remove(albumName);
            saveCustomAlbumNames();
            String detail;
            if (n > 0) {
                detail = "删除相册「" + albumName + "」，" + n + " 项移至 " + StorageLayout.UNSORTED_REL;
            } else {
                detail = "删除空相册「" + albumName + "」";
            }
            if (failed > 0) detail += "，另有 " + failed + " 项未能移出";
            MoveLog.add(this, "相册", detail);
        } else {
            MoveLog.add(this, "相册", "删除相册「" + albumName + "」未完成，" + n + " 项已移出，仍有文件留在相册内");
        }

        rebuildDeckList();
        int idx = Math.max(0, Math.min(deck.getIndex(), Math.max(0, deckItems.size() - 1)));
        deck.setData(deckItems, idx);
        rebuildAlbums();
        albumStrip.setData(albums, currentBucketName(), repository);
        updateAllUi(true);
        refreshGallery();
        refreshSettings();

        if (!dirGone) {
            toast("相册未能删除，请检查文件夹里是否有无法移动的文件");
        } else if (failed > 0) {
            toast("已删除相册，" + n + " 项已移入「" + StorageLayout.UNSORTED_NAME + "」，" + failed + " 项未移出");
        } else if (n > 0) {
            toast("已删除相册，" + n + " 项已移入「" + StorageLayout.UNSORTED_NAME + "」");
        } else {
            toast("已删除相册「" + albumName + "」");
        }
    }

    private void showNewAlbumDialog() {
        if (operationInProgress || deletingInProgress || loading) return;
        activeDialog = Dialogs.newAlbum(this, new Dialogs.NameValidator() {
            @Override
            public String validate(String name) {
                return validateAlbumName(name);
            }
        }, new Dialogs.OnNameSubmitted() {
            @Override
            public void onSubmitted(String name) {
                activeDialog = null;
                if (!ensureCustomAlbum(name)) {
                    toast("无法创建相册文件夹，请开启「所有文件访问权限」后重试");
                    return;
                }
                MoveLog.add(MainActivity.this, "相册", "新建相册「" + name + "」→ " + StorageLayout.ROOT_REL + name + "/");
                AlbumInfo created = null;
                for (AlbumInfo a : albums) {
                    if (a.name.equals(name)) {
                        created = a;
                        break;
                    }
                }
                if (created != null && !deckItems.isEmpty()) {
                    onAlbumTapped(created);
                }
                refreshSettings();
            }
        });
        activeDialog.setOnDismissListener(d -> activeDialog = null);
    }

    private String validateAlbumName(String name) {
        if (name == null || name.isEmpty()) return "请输入相册名称";
        if (name.length() > 20) return "相册名称最多 20 个字";
        if (name.equals(".") || name.equals("..") || name.startsWith(".")) return "相册名称不能以 . 开头";
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch < 0x20 || "\\/:*?\"<>|".indexOf(ch) >= 0) {
                return "相册名称不能包含 \\ / : * ? \" < > |";
            }
        }
        for (AlbumInfo a : albums) {
            if (a.name.equalsIgnoreCase(name)) return "已有同名相册「" + a.name + "」，换个名字试试";
        }
        return null;
    }

    private void loadCustomAlbumNames() {
        customAlbumNames.clear();
        String raw = prefs.getString(KEY_CUSTOM_ALBUMS, "");
        if (raw == null || raw.isEmpty()) return;
        String[] parts = raw.split(CUSTOM_SEP);
        for (String p : parts) {
            String s = p.trim();
            if (!s.isEmpty() && !customAlbumNames.contains(s)) customAlbumNames.add(s);
        }
    }

    private void saveCustomAlbumNames() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < customAlbumNames.size(); i++) {
            if (i > 0) sb.append(CUSTOM_SEP);
            sb.append(customAlbumNames.get(i));
        }
        prefs.edit().putString(KEY_CUSTOM_ALBUMS, sb.toString()).apply();
    }

    private void startMove(final MoveContext ctx, final boolean afterGrant) {
        if (operationInProgress) return;
        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingMoveCtx = ctx;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM_WRITE_ACTION);
            return;
        }
        operationInProgress = true;
        ctx.grantedRetry = afterGrant;
        deck.pausePlayback();
        moveExecutor.execute(() -> {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    final String uniqueName = uniqueDisplayNameInDir(ctx.item, ctx.toRel);
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.MediaColumns.RELATIVE_PATH, ctx.toRel);
                    if (!uniqueName.equals(ctx.item.displayName)) {
                        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName);
                    }
                    int rows = getContentResolver().update(ctx.item.uri, cv, null, null);
                    if (rows <= 0) throw new IllegalStateException("update returned 0");
                    mainHandler.post(() -> onMoveSuccess(ctx, uniqueName));
                } else {
                    LegacyResult res = legacyMove(ctx.item, ctx.toRel);
                    mainHandler.post(() -> onMoveSuccess(ctx, res.displayName));
                }
            } catch (android.app.RecoverableSecurityException rse) {
                mainHandler.post(() -> handleWriteSecurityFailure(ctx, rse.getUserAction().getActionIntent().getIntentSender()));
            } catch (SecurityException se) {
                mainHandler.post(() -> handleWriteSecurityFailure(ctx, null));
            } catch (Throwable t) {
                mainHandler.post(() -> failMove("移动失败，请重试"));
            }
        });
    }

    private void handleWriteSecurityFailure(MoveContext ctx, IntentSender recoverableSender) {
        operationInProgress = false;
        if (ctx.grantedRetry) {
            pendingMoveCtx = null;
            failMove("没有修改该文件的权限");
            return;
        }
        pendingMoveCtx = ctx;
        try {
            IntentSender sender = recoverableSender;
            if (sender == null) {
                if (Build.VERSION.SDK_INT < 30) throw new IllegalStateException("no sender");
                PendingIntent pi = MediaStore.createWriteRequest(getContentResolver(),
                        Collections.singletonList(ctx.item.uri));
                sender = pi.getIntentSender();
            }
            startIntentSenderForResult(sender, REQ_WRITE, null, 0, 0, 0);
        } catch (Throwable t) {
            pendingMoveCtx = null;
            failMove("无法请求修改权限");
        }
    }

    private void failMove(String message) {
        operationInProgress = false;
        pendingMoveCtx = null;
        toast(message);
    }

    private void onMoveSuccess(MoveContext ctx, String actualDisplayName) {
        operationInProgress = false;
        pendingMoveCtx = null;
        MediaItem item = ctx.item;
        item.displayName = actualDisplayName;
        item.relativePath = MediaRepository.normalizeDir(ctx.toRel);
        item.bucketName = ctx.toBucket == null ? "" : ctx.toBucket;
        item.absolutePath = StorageLayout.absoluteIn(ctx.toRel, actualDisplayName);
        if (!ctx.undo) {
            int removedAt = deckItems.indexOf(item);
            movedCount++;
            lastUndo = ctx;
            MoveLog.add(this, "移动", item.displayName + " → " + ctx.toBucket + "（" + StorageLayout.ROOT_REL + ctx.toBucket + "/）");
            rebuildDeckList();
            int newIndex = deckItems.isEmpty() ? 0
                    : Math.max(0, Math.min(removedAt < 0 ? deck.getIndex() : removedAt, deckItems.size() - 1));
            deck.setData(deckItems, newIndex);
            rebuildAlbums();
            albumStrip.setData(albums, currentBucketName(), repository);
            updateAllUi(true);
            refreshGallery();
            showSnackbar("已移入「" + ctx.toBucket + "」", "撤销", () -> undoMove(ctx), 4000);
        } else {
            movedCount = Math.max(0, movedCount - 1);
            lastUndo = null;
            MoveLog.add(this, "撤销", item.displayName + " 移回 "
                    + (ctx.toBucket == null || ctx.toBucket.isEmpty() ? "原目录" : "「" + ctx.toBucket + "」"));
            rebuildDeckList();
            int pos = deckItems.indexOf(item);
            if (pos < 0) pos = deckItems.isEmpty() ? 0 : Math.max(0, Math.min(ctx.originalIndex, deckItems.size() - 1));
            deck.setData(deckItems, pos);
            rebuildAlbums();
            albumStrip.setData(albums, currentBucketName(), repository);
            updateAllUi(true);
            refreshGallery();
            showSnackbar("已撤销移动", null, null, 2000);
        }
        refreshSettings();
    }

    private void undoMove(MoveContext previous) {
        if (previous == null || operationInProgress || deletingInProgress) return;
        if (lastUndo != previous) return;
        MoveContext undo = new MoveContext();
        undo.item = previous.item;
        undo.originalIndex = previous.originalIndex;
        undo.undo = true;
        undo.fromRel = previous.toRel;
        undo.fromBucket = previous.toBucket;
        undo.toRel = previous.fromRel;
        undo.toBucket = previous.fromBucket;
        startMove(undo, false);
    }

    private String uniqueDisplayNameInDir(MediaItem item, String targetRel) {
        String original = item.displayName;
        if (original == null || original.isEmpty()) {
            original = "media_" + item.id + (item.isVideo ? ".mp4" : ".jpg");
        }
        if (!nameExistsInDir(original, targetRel, item.id)) return original;
        String base = original;
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot > 0) {
            base = original.substring(0, dot);
            ext = original.substring(dot);
        }
        for (int i = 1; i <= 99; i++) {
            String candidate = base + " (" + i + ")" + ext;
            if (!nameExistsInDir(candidate, targetRel, item.id)) return candidate;
        }
        return base + "_" + System.currentTimeMillis() + ext;
    }

    private boolean nameExistsInDir(String name, String rel, long excludeId) {
        Cursor c = null;
        try {
            Uri q = MediaStore.Files.getContentUri("external");
            String[] proj = {MediaStore.MediaColumns._ID};
            String sel = MediaStore.MediaColumns.RELATIVE_PATH + "=? AND "
                    + MediaStore.MediaColumns.DISPLAY_NAME + "=? AND "
                    + MediaStore.MediaColumns._ID + "!=?";
            c = getContentResolver().query(q, proj, sel,
                    new String[]{rel, name, String.valueOf(excludeId)}, null);
            return c != null && c.moveToFirst();
        } catch (Throwable t) {
            // Fall back to checking the physical folder (works with All Files Access).
            try {
                File f = new File(StorageLayout.absoluteIn(rel, name));
                if (f.exists()) return true;
            } catch (Throwable ignored) {}
            try {
                File dir = new File(Environment.getExternalStorageDirectory(), rel);
                File f = new File(dir, name);
                return f.exists();
            } catch (Throwable ignored) {}
            return false;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
    }

    private LegacyResult legacyMove(MediaItem item, String targetRel) throws Exception {
        File src = new File(item.absolutePath);
        if (!src.exists()) throw new IllegalStateException("source missing");
        File rootDir = Environment.getExternalStorageDirectory();
        File destDir = new File(rootDir, targetRel);
        if (!destDir.exists() && !destDir.mkdirs()) throw new IllegalStateException("cannot create album folder");
        String name = src.getName();
        File dst = new File(destDir, name);
        if (dst.exists()) {
            String base = name;
            String ext = "";
            int dot = name.lastIndexOf('.');
            if (dot > 0) {
                base = name.substring(0, dot);
                ext = name.substring(dot);
            }
            for (int i = 1; i < 500; i++) {
                File candidate = new File(destDir, base + " (" + i + ")" + ext);
                if (!candidate.exists()) {
                    dst = candidate;
                    name = candidate.getName();
                    break;
                }
            }
        }
        boolean moved = src.renameTo(dst);
        if (!moved) {
            copyFile(src, dst);
            if (!src.delete()) {
                dst.delete();
                throw new IllegalStateException("cannot remove source");
            }
        }
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DATA, dst.getAbsolutePath());
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            getContentResolver().update(item.uri, cv, null, null);
        } catch (Throwable ignored) {}
        try {
            MediaScannerConnection.scanFile(getApplicationContext(), new String[]{dst.getAbsolutePath()}, null, null);
        } catch (Throwable ignored) {}
        LegacyResult r = new LegacyResult();
        r.displayName = name;
        return r;
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
    }

    // ------------------------------------------------------------------
    // Activity results & lifecycle
    // ------------------------------------------------------------------

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_WRITE) {
            operationInProgress = false;
            MoveContext ctx = pendingMoveCtx;
            pendingMoveCtx = null;
            if (resultCode == RESULT_OK && ctx != null) {
                startMove(ctx, true);
            } else {
                toast("已取消移动");
            }
        } else if (requestCode == REQ_DELETE) {
            if (resultCode == RESULT_OK && deleteAllSnapshot != null) {
                List<PendingEntry> snapshot = deleteAllSnapshot;
                deleteAllSnapshot = null;
                finishDelete(snapshot, 0);
            } else {
                deleteAllSnapshot = null;
                deletingInProgress = false;
                operationInProgress = false;
                toast("已取消删除");
            }
        } else if (requestCode == REQ_GAL_DELETE) {
            if (resultCode == RESULT_OK && galleryDeleteSnapshot != null) {
                List<MediaItem> snapshot = galleryDeleteSnapshot;
                galleryDeleteSnapshot = null;
                finishGalleryDelete(snapshot, 0);
            } else {
                galleryDeleteSnapshot = null;
                deletingInProgress = false;
                operationInProgress = false;
                toast("已取消删除");
            }
        } else if (requestCode == REQ_DELETE_COMPAT) {
            if (compatCurrent != null && deleteQueue != null) {
                if (resultCode == RESULT_OK) {
                    try {
                        int rows = getContentResolver().delete(compatCurrent.item.uri, null, null);
                        if (rows > 0) deleteSuccesses.add(compatCurrent);
                    } catch (Throwable ignored) {}
                    deleteQueueIndex++;
                    compatCurrent = null;
                    processDeleteQueue();
                } else {
                    List<PendingEntry> success = new ArrayList<>(deleteSuccesses);
                    int failed = deleteQueue.size() - success.size();
                    clearDeleteQueueState();
                    finishDelete(success, failed);
                    toast("已取消剩余删除");
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (reloadAfterSettings) {
            reloadAfterSettings = false;
            if (!hasMediaPermission()) {
                showPermissionState();
            } else if (needAllFilesGate()) {
                showAllFilesState();
            } else {
                ensureRootDir();
                if (!loading) startLoad();
            }
        }
        refreshSettings();
        syncAlbumsFromDisk();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (deck != null) deck.pausePlayback();
        if (viewer != null && viewer.isOpen()) viewer.onHostPause();
        if (filterPopup != null && filterPopup.isShowing()) filterPopup.dismiss();
    }

    @Override
    public void onBackPressed() {
        if (viewer != null && viewer.getVisibility() == View.VISIBLE) {
            viewer.close();
            return;
        }
        if (currentTab == TAB_GALLERY && galleryView != null && galleryView.isSelecting()) {
            galleryView.exitSelection();
            return;
        }
        if (trashSheet != null && trashSheet.isOpen()) {
            trashSheet.dismiss();
            return;
        }
        if (guideOverlay != null && guideOverlay.isOpen()) {
            guideOverlay.hide();
            return;
        }
        if (currentTab != TAB_ORGANIZE) {
            selectTab(TAB_ORGANIZE, true);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("fasttidy_tab", currentTab);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacksAndMessages(null);
        if (activeDialog != null && activeDialog.isShowing()) {
            try { activeDialog.dismiss(); } catch (Throwable ignored) {}
        }
        if (repository != null) repository.shutdown();
        if (moveExecutor != null) moveExecutor.shutdownNow();
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
