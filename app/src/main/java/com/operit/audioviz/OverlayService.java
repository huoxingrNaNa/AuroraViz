package com.operit.audioviz;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** 悬浮窗前台服务：承载可视化视图、音频采集与窗口拖拽交互。 */
public class OverlayService extends Service {

    public static final String ACTION_START = "com.operit.audioviz.action.START";
    public static final String ACTION_STOP = "com.operit.audioviz.action.STOP";
    /** 只关闭状态栏卡片，不影响监听 */
    public static final String ACTION_HIDE_CARD = "com.operit.audioviz.action.HIDE_CARD";
    public static final String ACTION_STATE = "com.operit.audioviz.action.STATE";
    public static final String ACTION_ERROR = "com.operit.audioviz.action.ERROR";
    public static final String ACTION_APPLY = "com.operit.audioviz.action.APPLY";
    /**
     * 仅在本次全屏预览期间临时收起 / 恢复悬浮窗。
     * 与 ACTION_APPLY 的区别：不写 Prefs.overlayEnabled，用户"显示悬浮窗"的设置保持原样。
     */
    public static final String ACTION_TEMP_OVERLAY = "com.operit.audioviz.action.TEMP_OVERLAY";
    /** 悬浮窗被隐藏（但监听继续） */
    public static final String ACTION_OVERLAY_CHANGED = "com.operit.audioviz.action.OVERLAY_CHANGED";
    /** 卡片上的「重连媒体信息」：强制重绑通知监听服务，不影响监听本身 */
    public static final String ACTION_RECONNECT_MEDIA = "com.operit.audioviz.action.RECONNECT_MEDIA";

    public static final String EXTRA_SOURCE = "source";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";
    public static final String EXTRA_MESSAGE = "message";
    public static final String EXTRA_SHOW_OVERLAY = "show_overlay";
    /** true=临时收起 false=恢复 */
    public static final String EXTRA_TEMP_HIDE = "temp_hide";

    private static final String CHANNEL_ID = "aurora_overlay";
    private static final int NOTIF_ID = 1001;

    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private FrameLayout overlayView;
    private VisualizerView viz;
    /** 全屏预览期间临时收起浮窗（只影响窗口，不影响 Prefs.overlayEnabled） */
    private boolean tempHidden = false;
    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private final Handler main = new Handler(Looper.getMainLooper());

    private MediaProjection.Callback projectionCallback;

    private float downRawX, downRawY;
    private int startX, startY;
    private long lastTapAt = 0L;
    private boolean dragMoved = false;
    private final Runnable longPressHide = () -> {
        if (!dragMoved) hideOverlayKeepRunning();
    };

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    /** 双声道只对柱状/示波生效，其余样式一律单声道 */
    private int curStereoMode() {
        int st = Prefs.style(this);
        boolean ok = (st == Style.COLUMN.ordinal() || st == Style.SCOPE.ordinal())
                && Prefs.stereoOn(this);
        return ok ? Prefs.stereoMode(this) + 1 : 0;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_RECONNECT_MEDIA.equals(intent.getAction())) {
            // 卡片上的「重连媒体信息」：只重绑通知监听，不动采集和悬浮窗
            if (!running) {
                stopSelf();
                return START_NOT_STICKY;
            }
            MediaWatcher.get().forceReconnect(this);
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_HIDE_CARD.equals(intent.getAction())) {
            // 只关掉状态栏卡片，监听继续跑
            Prefs.setLiveCard(this, false);
            TextCard.get().stop();
            broadcastState();
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            shutdown();
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_TEMP_OVERLAY.equals(intent.getAction())) {
            if (!running) {
                stopSelf();
                return START_NOT_STICKY;
            }
            tempHidden = intent.getBooleanExtra(EXTRA_TEMP_HIDE, true);
            if (tempHidden) {
                // 只摘掉窗口，不动 Prefs.overlayEnabled，退出全屏时原样还原
                hideOverlay();
            } else if (Prefs.overlayEnabled(this)) {
                showOverlay();
            }
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_APPLY.equals(intent.getAction())) {
            if (!running) {
                stopSelf();
                return START_NOT_STICKY;
            }
            boolean wantOverlay = intent.getBooleanExtra(EXTRA_SHOW_OVERLAY,
                    Prefs.overlayEnabled(this));
            Prefs.setOverlayEnabled(this, wantOverlay);
            if (wantOverlay && overlayView != null && params != null) {
                params.alpha = Prefs.alpha(this);
                // 尺寸也在这里同步：否则拖“悬浮窗尺寸”滑块要重启才生效
                float ratio = Prefs.size(this);
                int ow = (int) (dp(300) * ratio);
                int oh = (int) (dp(168) * ratio);
                if (ow >= dp(80) && oh >= dp(45)) {
                    int[] fit = fitToScreen(ow, oh);
                    params.width = fit[0];
                    params.height = fit[1];
                    // 尺寸变了要把位置重新夹回屏幕内：否则放大后窗口会有一部分跑到屏幕外
                    DisplayMetrics dm2 = getResources().getDisplayMetrics();
                    params.x = Math.max(0, Math.min(params.x,
                            Math.max(0, dm2.widthPixels - params.width)));
                    params.y = Math.max(0, Math.min(params.y,
                            Math.max(0, usableHeight() - params.height)));
                }
                if (viz != null) viz.setDrawBackground(!Prefs.bare(this));
                try {
                    wm.updateViewLayout(overlayView, params);
                } catch (Exception ignored) {
                }
            }
            if (wantOverlay) {
                if (overlayView == null) {
                    showOverlay();
                } else if (viz != null) {
                    viz.setStyle(Style.byIndex(Prefs.style(this)));
                    viz.setPalette(Palette.byIndex(Prefs.palette(this)));
                    viz.setDrawBackground(!Prefs.bare(this));
                    viz.setPeakMode(Prefs.peakGlow(this));
                    viz.setIdleAnim(Prefs.idleAnim(this));
                    viz.setIdleThrottle(Prefs.idleThrottle(this));
                    viz.setFreqAxis(Prefs.freqAxis(this));
                    viz.setShowModeLabel(Prefs.modeLabel(this));
                    viz.setStereo(curStereoMode());
                    viz.setSmoothTau(Prefs.vizSmoothTau(this));
                    viz.setRenderHz(Prefs.vizHzValue(Prefs.vizHz(this)));
                    // 设置变更时同步向系统申请刷新率
                    if (params != null && overlayView != null) {
                        Refresh.apply(params, this);
                        try {
                            wm.updateViewLayout(overlayView, params);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } else {
                hideOverlay();
            }
            return START_NOT_STICKY;
        }

        int source = intent != null
                ? intent.getIntExtra(EXTRA_SOURCE, Prefs.SOURCE_MIC)
                : Prefs.SOURCE_MIC;

        if (running) {
            // 热切换：已在监听中，先释放旧的采集源（服务/通知/浮窗都保留）
            stopCaptureOnly();
        }
        // 前台服务起不来（权限被撤等）时 fail() 内部已经收尾，直接返回，别继续往下启动采集
        if (!startForegroundCompat(source)) return START_NOT_STICKY;

        boolean ok;
        if (source == Prefs.SOURCE_SYSTEM) {
            ok = startSystemCapture(intent);
        } else {
            ok = AudioEngine.get().startMicrophone(this);
            if (!ok) {
                fail("麦克风启动失败，请检查录音权限是否已被系统或其他应用占用");
                return START_NOT_STICKY;
            }
        }

        if (!ok) return START_NOT_STICKY;

        boolean wantOverlay = intent == null
                || intent.getBooleanExtra(EXTRA_SHOW_OVERLAY, Prefs.overlayEnabled(this));
        Prefs.setOverlayEnabled(this, wantOverlay);
        // 浮窗建不起来时 showOverlay() 内部已经 fail() -> shutdown()，
        // 这里必须直接返回；否则下面又会把 running 置回 true，
        // 界面显示"正在监听"而服务其实已经被自己停掉了。
        if (wantOverlay && !showOverlay()) {
            return START_NOT_STICKY;
        }
        running = true;
        if (Prefs.liveCard(this)) {
            TextCard.get().start(this);
        }
        broadcastState();
        return START_NOT_STICKY;
    }

    /** 隐藏悬浮窗但保持监听运行 */
    /** 松手后离屏幕边不足 24dp 就贴边，省得手动对齐 */
    private void snapToEdges() {
        if (params == null || overlayView == null) return;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int sw = dm.widthPixels;
        int sh = usableHeight();
        int m = dp(24);
        int nx = params.x;
        int ny = params.y;
        if (nx < m) nx = 0;
        else if (nx + params.width > sw - m) nx = Math.max(0, sw - params.width);
        if (ny < m) ny = 0;
        else if (ny + params.height > sh - m) ny = Math.max(0, sh - params.height);
        if (nx == params.x && ny == params.y) return;
        params.x = nx;
        params.y = ny;
        try {
            wm.updateViewLayout(overlayView, params);
        } catch (Exception ignored) {
        }
    }

    private void hideOverlayKeepRunning() {
        Prefs.setOverlayEnabled(this, false);
        hideOverlay();
        Intent i = new Intent(ACTION_OVERLAY_CHANGED).setPackage(getPackageName());
        sendBroadcast(i);
    }

    private void hideOverlay() {
        if (overlayView != null && wm != null) {
            try {
                wm.removeView(overlayView);
            } catch (Exception ignored) {
            }
        }
        overlayView = null;
        viz = null;
    }

    private boolean startSystemCapture(Intent intent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        if (intent == null) return false;
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent data = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class)
                : intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if (data == null) {
            fail("未获得屏幕录制授权，无法捕获系统音频");
            return false;
        }
        MediaProjectionManager mpm =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (mpm == null) {
            fail("系统不支持音频回放捕获");
            return false;
        }
        try {
            projection = mpm.getMediaProjection(resultCode, data);
        } catch (Exception e) {
            projection = null;
        }
        if (projection == null) {
            fail("无法创建音频捕获会话，请重新授权");
            return false;
        }
        projectionCallback = new MediaProjection.Callback() {
            @Override
            public void onStop() {
                main.post(() -> {
                    if (!AudioEngine.get().isRunning()) return;
                    // 用户或其他系统界面结束了投屏授权
                    fail("系统音频捕获授权已结束");
                });
            }
        };
        projection.registerCallback(projectionCallback, main);

        boolean ok = AudioEngine.get().startPlaybackCapture(this, projection);
        if (!ok) {
            fail("系统音频捕获失败：当前应用可能禁止被录制，请改用麦克风模式");
            return false;
        }
        ensureVirtualDisplay();
        scheduleSilenceCheck();
        return true;
    }

    /**
     * 某些 ROM 只有在 MediaProjection 真正在投屏时才输出音频帧，
     * 这里创建一个 2x2 的极小虚拟显示用于保活（不显示给用户）。
     */
    private void ensureVirtualDisplay() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        if (projection == null || virtualDisplay != null) return;
        try {
            int density = getResources().getDisplayMetrics().densityDpi;
            imageReader = ImageReader.newInstance(2, 2, PixelFormat.RGBA_8888, 2);
            virtualDisplay = projection.createVirtualDisplay("aurora-audio-capture",
                    2, 2, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    imageReader.getSurface(), null, main);
        } catch (Throwable ignored) {
            releaseVirtualDisplay();
        }
    }

    private void releaseVirtualDisplay() {
        if (virtualDisplay != null) {
            try {
                virtualDisplay.release();
            } catch (Throwable ignored) {
            }
            virtualDisplay = null;
        }
        if (imageReader != null) {
            try {
                imageReader.close();
            } catch (Throwable ignored) {
            }
            imageReader = null;
        }
    }

    /** 系统音频模式启动后一段时间仍无有效声压，提示可能被目标应用禁止捕获 */
    private void scheduleSilenceCheck() {
        main.postDelayed(() -> {
            if (!running) return;
            AudioEngine engine = AudioEngine.get();
            if (engine.silenceMs() > 6000L) {
                if (engine.frames() == 0L) {
                    sendWarn("未收到任何音频帧：该应用禁止被录制（Android 限制），请改用麦克风模式");
                } else {
                    sendWarn("已收到音频帧但内容为静音：请确认被监听的应用正在出声");
                }
            }
        }, 9000L);
    }

    private void sendWarn(String msg) {
        Intent i = new Intent(ACTION_ERROR).setPackage(getPackageName());
        i.putExtra(EXTRA_MESSAGE, msg);
        sendBroadcast(i);
    }

    private void fail(String msg) {
        Intent i = new Intent(ACTION_ERROR).setPackage(getPackageName());
        i.putExtra(EXTRA_MESSAGE, msg);
        sendBroadcast(i);
        shutdown();
    }

    private void broadcastState() {
        Intent i = new Intent(ACTION_STATE).setPackage(getPackageName());
        i.putExtra("running", running);
        sendBroadcast(i);
    }

    // ------------------------------------------------------------ 前台通知

    private boolean startForegroundCompat(int source) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel("aurora_fg_card", "实时分析卡片",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("把播放信息以实时活动形式显示");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, OverlayService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = source == Prefs.SOURCE_SYSTEM ? "正在监听系统音频" : "正在监听麦克风";

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, "aurora_fg_card")
                : new Notification.Builder(this);
        b.setContentTitle(title)
                .setContentText("监听中，点击进入应用设置")
                // 单色状态栏图标（彩色自适应图标在通知栏里会显示成一块渐变方块）
                .setSmallIcon(R.drawable.ic_stat_viz)
                .setOngoing(true)
                .setContentIntent(pi)
                // 注意：这里不设 setColorized(true)/setColor —— ColorOS 会把 color
                // 直接当成整条通知的背景色，导致通知栏发蓝
                .setStyle(new Notification.BigTextStyle().bigText("监听中，点击进入应用设置"))
                .addAction(new Notification.Action.Builder(null, "停止", stopPi).build());

        Notification n = b.build();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                int type = source == Prefs.SOURCE_SYSTEM
                        ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                        : ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                startForeground(NOTIF_ID, n, type);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Throwable t) {
            // 典型场景：Android 14+ 录音权限被中途撤销，
            // 带 FOREGROUND_SERVICE_TYPE_MICROPHONE 启动前台服务会抛 SecurityException。
            // 不接住就是整个进程崩溃，这里改成给用户一句提示并收尾。
            android.util.Log.w("AuroraViz", "startForeground fail " + t);
            fail("前台服务启动失败：" + t.getClass().getSimpleName()
                    + "（请检查录音 / 通知权限是否被撤销）");
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------ 悬浮窗

    /**
     * 把想要的窗口尺寸压进屏幕内（保持宽高比）。
     * 尺寸比例最大 2.40，按 300dp 基准算会超过屏宽，直接交给系统会有一部分落在屏幕外。
     */
    private int[] fitToScreen(int w, int h) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int maxW = Math.max(dp(80), dm.widthPixels - dp(4));
        int maxH = Math.max(dp(45), usableHeight() - dp(4));
        if (w <= maxW && h <= maxH) return new int[]{w, h};
        float s = Math.min(maxW / (float) w, maxH / (float) h);
        int nw = Math.max(dp(80), (int) (w * s));
        int nh = Math.max(dp(45), (int) (h * s));
        return new int[]{nw, nh};
    }

    /** 底部导航条高度（手势条/三键），拿不到就按 0 处理 */
    private int navBarHeightPx() {
        try {
            int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            if (id != 0) {
                int v = getResources().getDimensionPixelSize(id);
                if (v > 0 && v < dp(200)) return v;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /**
     * 浮窗可用的屏幕高度。
     * 原来直接用 dm.heightPixels，等于把底部导航条也算进去了：
     * 浮窗拖到底时最后 154px 压在导航条下面，看起来就是"被切掉一块"。
     */
    private int usableHeight() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.max(dp(45), dm.heightPixels - navBarHeightPx());
    }

    /**
     * 创建悬浮窗。
     *
     * @return true=窗口可用（已存在，或临时收起所以不该显示，都不算失败）；
     *         false=创建失败，内部已调用 fail() 收尾
     */
    private boolean showOverlay() {
        if (overlayView != null) return true;
        // 全屏预览期间不许被其他地方顺手弹回来：这是"不该显示"，不是失败
        if (tempHidden) return true;

        overlayView = new FrameLayout(this);
        viz = new VisualizerView(this);
        viz.setDimParticles(true);   // 只有悬浮窗减亮；预览/全屏/导出保持原样
        viz.setDrawBackground(!Prefs.bare(this));
        viz.setShowModeLabel(Prefs.modeLabel(this));
        viz.setPeakMode(Prefs.peakGlow(this));
        viz.setIdleAnim(Prefs.idleAnim(this));
        viz.setIdleThrottle(Prefs.idleThrottle(this));
        viz.setFreqAxis(Prefs.freqAxis(this));
        viz.setModeLabelAnchor(2);  // 浮窗：顶部居中
        viz.setLabelTopDp(11f);
        viz.setLabelRightDp(7f);  // 竖排更贴右边缘
        viz.setStereo(curStereoMode());
        viz.setStyle(Style.byIndex(Prefs.style(this)));
        viz.setPalette(Palette.byIndex(Prefs.palette(this)));
        overlayView.addView(viz, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 关闭按钮
        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextColor(0xCCFFFFFF);
        close.setTextSize(10f);
        close.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(0x4D000000);
        gd.setStroke(dp(1), 0x44FFFFFF);
        close.setBackground(gd);
        // 只隐藏浮窗，继续在后台监听（要真正停止请用主按钮或通知栏“停止”）
        close.setOnClickListener(v -> hideOverlayKeepRunning());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(22), dp(22),
                Gravity.TOP | Gravity.END);
        clp.topMargin = dp(8);
        clp.rightMargin = dp(4);
        overlayView.addView(close, clp);

        float ratio = Prefs.size(this);
        int w = (int) (dp(300) * ratio);
        int h = (int) (dp(168) * ratio);
        // 再兜一次底：宁可显示默认尺寸，也不要拿一个 0×0 的窗口
        if (w < dp(80) || h < dp(45)) {
            android.util.Log.w("AuroraViz", "overlay size too small, ratio=" + ratio
                    + " -> fallback 1.0");
            ratio = 1.0f;
            w = dp(300);
            h = dp(168);
        }
        int[] fit = fitToScreen(w, h);
        if (fit[0] != w || fit[1] != h) {
            // “大”档按 300dp*1.7333 算出来会超过屏宽，直接压到屏幕内
            android.util.Log.i("AuroraViz", "overlay size clamped " + w + "x" + h
                    + " -> " + fit[0] + "x" + fit[1]);
        }
        w = fit[0];
        h = fit[1];
        android.util.Log.i("AuroraViz", "overlay size ratio=" + ratio + " w=" + w + " h=" + h);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(w, h, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;

        DisplayMetrics dm = getResources().getDisplayMetrics();
        params.alpha = Prefs.alpha(this);
        int savedX = Prefs.posX(this), savedY = Prefs.posY(this);
        if (savedX != Integer.MIN_VALUE && savedY != Integer.MIN_VALUE) {
            // 恢复上次位置，并 clamp 在屏幕内
            params.x = Math.max(0, Math.min(savedX, Math.max(0, dm.widthPixels - w)));
            params.y = Math.max(0, Math.min(savedY, Math.max(0, usableHeight() - h)));
        } else {
            params.x = Math.max(0, dm.widthPixels - w - dp(10));
            params.y = Math.max(dp(80), (int) (dm.heightPixels * 0.12f));
        }

        overlayView.setOnTouchListener(this::onOverlayTouch);

        // 向系统申请悬浮窗刷新率（否则高刷屏上多半只给 60Hz）
        Refresh.apply(params, this);

        try {
            wm.addView(overlayView, params);
        } catch (Exception e) {
            overlayView = null;
            viz = null;
            fail("悬浮窗添加失败，请确认已授予“显示在其他应用上层”权限");
            return false;
        }
        return true;
    }

    private boolean onOverlayTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                downRawY = e.getRawY();
                startX = params.x;
                startY = params.y;
                dragMoved = false;
                main.removeCallbacks(longPressHide);
                main.postDelayed(longPressHide, 700);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                // 尺寸只在设置里调（滑块 + 小/中/大三档）。
                // 悬浮窗上的双指缩放已经移除：两个入口写同一个值，捏合那条路还曾把 0 存进 Prefs，
                // 导致窗口变成 0×0 永久隐身，得不偿失。
                main.removeCallbacks(longPressHide);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downRawX;
                float dy = e.getRawY() - downRawY;
                if (Math.abs(dx) > dp(3) || Math.abs(dy) > dp(3)) {
                    dragMoved = true;
                    main.removeCallbacks(longPressHide);
                    params.x = startX + (int) dx;
                    params.y = startY + (int) dy;
                    try {
                        wm.updateViewLayout(overlayView, params);
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP:
                return true;
            case MotionEvent.ACTION_UP: {
                main.removeCallbacks(longPressHide);
                float adx = Math.abs(e.getRawX() - downRawX);
                float ady = Math.abs(e.getRawY() - downRawY);
                if (dragMoved || adx >= dp(6) || ady >= dp(6)) {
                    snapToEdges();
                    // 记住位置，下次启动直接恢复
                    Prefs.setPos(this, params.x, params.y);
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastTapAt < 320) {
                        lastTapAt = 0;
                        cycleStyle();
                    } else {
                        lastTapAt = now;
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                main.removeCallbacks(longPressHide);
                return true;
            default:
                return false;
        }
    }

    private void cycleStyle() {
        int next = (Prefs.style(this) + 1) % Style.count();
        Prefs.setStyle(this, next);
        if (viz != null) viz.setStyle(Style.byIndex(next));
        broadcastState();
    }

    // ------------------------------------------------------------ 清理

    /** 只停采集（引擎 + 投屏会话），服务与浮窗继续存在，用于切换音源 */
    private void stopCaptureOnly() {
        AudioEngine.get().stop();
        releaseVirtualDisplay();
        if (projection != null) {
            try {
                if (projectionCallback != null) {
                    projection.unregisterCallback(projectionCallback);
                }
                projection.stop();
            } catch (Exception ignored) {
            }
            projection = null;
            projectionCallback = null;
        }
    }

    private void shutdown() {
        AudioEngine.get().stop();
        releaseVirtualDisplay();
        if (projection != null) {
            try {
                if (projectionCallback != null) {
                    projection.unregisterCallback(projectionCallback);
                }
                projection.stop();
            } catch (Exception ignored) {
            }
            projection = null;
            projectionCallback = null;
        }
        if (overlayView != null && wm != null) {
            try {
                wm.removeView(overlayView);
            } catch (Exception ignored) {
            }
            overlayView = null;
        }
        viz = null;
        if (!Prefs.liveWhenIdle(this)) {
            TextCard.get().stop();
        }
        tempHidden = false;
        running = false;
        broadcastState();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        AudioEngine.get().stop();
        releaseVirtualDisplay();
        if (overlayView != null && wm != null) {
            try {
                wm.removeView(overlayView);
            } catch (Exception ignored) {
            }
            overlayView = null;
        }
        if (!Prefs.liveWhenIdle(this)) {
            TextCard.get().stop();
        }
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // 让悬浮窗在用户划掉任务后仍继续，除非用户主动关闭
        super.onTaskRemoved(rootIntent);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}