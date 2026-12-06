package com.operit.audioviz;

import android.content.Context;
import android.content.SharedPreferences;

/** 轻量配置存储（主界面与悬浮窗服务共享） */
public final class Prefs {

    private static final String FILE = "aurora_prefs";
    private static final String K_STYLE = "style";
    private static final String K_PALETTE = "palette";
    private static final String K_SOURCE = "source";
    private static final String K_SIZE = "size";
    private static final String K_SENS = "sens";
    private static final String K_AUTO_SENS = "auto_sens";
    private static final String K_FREQ_AXIS = "freq_axis";
    private static final String K_STEREO_LOG = "stereo_log";
    private static final String K_MODE_LABEL = "mode_label";
    private static final String K_OVERLAY = "overlay_on";
    private static final String K_UI_STYLE = "ui_style";
    private static final String K_PEAK = "peak_glow";
    private static final String K_C0 = "custom_c0";
    private static final String K_C1 = "custom_c1";
    private static final String K_C2 = "custom_c2";
    private static final String K_IDLE = "idle_anim";
    /** 待机时把绘制压到 30fps（默认开） */
    private static final String K_IDLE_THROTTLE = "idle_throttle";
    /** 应用内保持屏幕常亮 */
    private static final String K_KEEP_ON = "keep_screen_on";
    /** 全屏预览时是否隐藏系统栏（部分 ROM 在沉浸态会把窗口锁 60Hz，可关掉试试） */
    private static final String K_FS_HIDE_BARS = "fs_hide_bars";
    /** 全屏预览是否允许横屏（关掉可用来判断"转屏请求"是否触发了降档） */
    private static final String K_FS_LANDSCAPE = "fs_landscape";
    private static final String K_DIAG = "diag_on";
    private static final String K_STEREO = "stereo_on";
    private static final String K_STEREO_MODE = "stereo_mode";
    private static final String K_ALPHA = "overlay_alpha";
    private static final String K_BARE = "overlay_bare";
    private static final String K_POSX = "overlay_x";
    private static final String K_POSY = "overlay_y";
    /** 状态栏实时卡片（岛）总开关 */
    private static final String K_LIVE_CARD = "live_card";
    /** 未监听时是否也保留上岛卡片（默认关：只在监听期间显示） */
    private static final String K_LIVE_IDLE = "live_when_idle";
    /** 状态栏胶囊显示内容的模式 0=BPM 1=音名 2=dB 3=歌名 */
    private static final String K_LIVE_MODE = "live_mode";
    /** 胶囊里的歌名：false=简略（中间省略） true=详细（完整，由系统截尾） */
    private static final String K_NAME_FULL = "live_name_full";
    /** 刷视频（抖音/快手/B站等）时是否自动隐藏实时卡片 */
    private static final String K_HIDE_VIDEO = "live_hide_video";
    /** 是否已经讲过"上岛需要什么条件"（只弹一次） */
    private static final String K_LIVE_TIP = "live_tip_shown";

    public static final int SOURCE_MIC = 0;
    public static final int SOURCE_SYSTEM = 1;

    private static final String K_REC_RES = "rec_res";
    private static final String K_REC_FPS = "rec_fps";
    private static final String K_REC_BR = "rec_br";
    private static final String K_SMOOTH = "viz_smooth";
    private static final String K_VIZ_HZ = "viz_hz";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int style(Context c) {
        return sp(c).getInt(K_STYLE, 0);
    }

    public static void setStyle(Context c, int v) {
        sp(c).edit().putInt(K_STYLE, v).apply();
    }

    public static int palette(Context c) {
        return sp(c).getInt(K_PALETTE, 0);
    }

    public static void setPalette(Context c, int v) {
        sp(c).edit().putInt(K_PALETTE, v).apply();
    }

    public static int source(Context c) {
        return sp(c).getInt(K_SOURCE, SOURCE_MIC);
    }

    public static void setSource(Context c, int v) {
        sp(c).edit().putInt(K_SOURCE, v).apply();
    }

    /** 悬浮窗尺寸比例下限（与界面滑块的 0.55 对齐，留一点余量） */
    private static final float SIZE_MIN = 0.40f;
    /** 悬浮窗尺寸比例上限（窗口最宽 660dp ≈ 2.2 倍） */
    private static final float SIZE_MAX = 2.40f;

    /**
     * 悬浮窗尺寸比例。
     *
     * 读的时候也必须夹一次：历史版本在双指缩放的收手回调里写过
     * `params.width / dp(300f)`，params.width 为 0 时就把 0 存进了 Prefs，
     * 之后每次启动窗口都是 0×0——看得见才怪，而且看不见就没法再捏回来。
     * 这里把脏数据（0/负数/NaN）直接当默认值用，用户一升级就自愈。
     */
    public static float size(Context c) {
        float v = sp(c).getFloat(K_SIZE, 1.0f);
        if (!(v >= SIZE_MIN)) return 1.0f;   // NaN / 0 / 负数
        return Math.min(v, SIZE_MAX);
    }

    public static void setSize(Context c, float v) {
        if (!(v >= SIZE_MIN)) v = 1.0f;
        if (v > SIZE_MAX) v = SIZE_MAX;
        sp(c).edit().putFloat(K_SIZE, v).apply();
    }

    /** 灵敏度 0.4f ~ 2.6f */
    public static float sens(Context c) {
        return sp(c).getFloat(K_SENS, 1.0f);
    }

    public static void setSens(Context c, float v) {
        sp(c).edit().putFloat(K_SENS, v).apply();
    }
    public static boolean autoSens(Context c) {
        return sp(c).getBoolean(K_AUTO_SENS, true);
    }

    public static void setAutoSens(Context c, boolean v) {
        sp(c).edit().putBoolean(K_AUTO_SENS, v).apply();
    }
    public static boolean freqAxis(Context c) {
        return sp(c).getBoolean(K_FREQ_AXIS, false);
    }

    public static boolean modeLabel(Context c) {
        return sp(c).getBoolean(K_MODE_LABEL, true);
    }

    public static void setModeLabel(Context c, boolean v) {
        sp(c).edit().putBoolean(K_MODE_LABEL, v).apply();
    }

    public static boolean stereoLog(Context c) {
        return sp(c).getBoolean(K_STEREO_LOG, false);
    }

    public static void setStereoLog(Context c, boolean v) {
        sp(c).edit().putBoolean(K_STEREO_LOG, v).apply();
    }

    public static void setFreqAxis(Context c, boolean v) {
        sp(c).edit().putBoolean(K_FREQ_AXIS, v).apply();
    }



    /** 是否显示悬浮窗（关闭时只在应用内可视化） */
    public static boolean overlayEnabled(Context c) {
        return sp(c).getBoolean(K_OVERLAY, true);
    }

    public static void setOverlayEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean(K_OVERLAY, v).apply();
    }

    /** 界面风格：0 深空 / 1 纯黑 / 2 跟随系统 */
    public static int uiStyle(Context c) {
        return sp(c).getInt(K_UI_STYLE, 0);
    }

    public static void setUiStyle(Context c, int v) {
        sp(c).edit().putInt(K_UI_STYLE, v).apply();
    }

    /** 柱状模式峰值标记：0 发光粒子 / 1 细线 / 2 关闭 */
    public static int peakGlow(Context c) {
        return sp(c).getInt(K_PEAK, 0);
    }

    public static void setPeakGlow(Context c, int v) {
        sp(c).edit().putInt(K_PEAK, v).apply();
    }

    /** 自定义配色：{起始, 中间, 结束} */
    public static int[] customColors(Context c) {
        return new int[]{
                sp(c).getInt(K_C0, 0xFF00F5FF),
                sp(c).getInt(K_C1, 0xFF7B5CFF),
                sp(c).getInt(K_C2, 0xFFFF2ED1)
        };
    }

    public static boolean idleAnim(Context c) {
        return sp(c).getBoolean(K_IDLE, true);
    }
    public static void setIdleAnim(Context c, boolean v) {
        sp(c).edit().putBoolean(K_IDLE, v).apply();
    }

    /** 待机（没有音频在跑、只画呼吸动画）时把绘制压到 30fps 省电省热；关掉则跟随档位满帧 */
    public static boolean idleThrottle(Context c) {
        return sp(c).getBoolean(K_IDLE_THROTTLE, true);
    }
    public static void setIdleThrottle(Context c, boolean v) {
        sp(c).edit().putBoolean(K_IDLE_THROTTLE, v).apply();
    }
    /** 应用内保持屏幕常亮（全屏预览时无论开关都会临时常亮） */
    public static boolean keepOn(Context c) {
        return sp(c).getBoolean(K_KEEP_ON, false);
    }
    public static void setKeepOn(Context c, boolean v) {
        sp(c).edit().putBoolean(K_KEEP_ON, v).apply();
    }

    /** 全屏预览时是否隐藏状态栏 / 导航栏（默认隐藏） */
    public static boolean fsHideBars(Context c) {
        return sp(c).getBoolean(K_FS_HIDE_BARS, true);
    }

    public static void setFsHideBars(Context c, boolean v) {
        sp(c).edit().putBoolean(K_FS_HIDE_BARS, v).apply();
    }

    /** 全屏预览是否允许横屏（默认允许） */
    public static boolean fsAllowLandscape(Context c) {
        return sp(c).getBoolean(K_FS_LANDSCAPE, true);
    }

    public static void setFsAllowLandscape(Context c, boolean v) {
        sp(c).edit().putBoolean(K_FS_LANDSCAPE, v).apply();
    }

    public static boolean diag(Context c) {
        return sp(c).getBoolean(K_DIAG, true);
    }

    public static void setDiag(Context c, boolean v) {
        sp(c).edit().putBoolean(K_DIAG, v).apply();
    }

    /** 双声道可视化开关 */
    public static boolean stereoOn(Context c) {
        return sp(c).getBoolean(K_STEREO, false);
    }

    public static void setStereoOn(Context c, boolean v) {
        sp(c).edit().putBoolean(K_STEREO, v).apply();
    }

    /** 双声道布局：0=上下 1=左右 2=叠加 */
    public static int stereoMode(Context c) {
        return sp(c).getInt(K_STEREO_MODE, 0);
    }

    public static void setStereoMode(Context c, int v) {
        sp(c).edit().putInt(K_STEREO_MODE, v).apply();
    }

    /** 悬浮窗不透明度 0.25f ~ 1.0f */
    public static float alpha(Context c) {
        return sp(c).getFloat(K_ALPHA, 1.0f);
    }

    public static void setAlpha(Context c, float v) {
        sp(c).edit().putFloat(K_ALPHA, v).apply();
    }

    /** 透明背景：不画卡片底色，只留波形 */
    public static boolean bare(Context c) {
        return sp(c).getBoolean(K_BARE, false);
    }

    public static void setBare(Context c, boolean v) {
        sp(c).edit().putBoolean(K_BARE, v).apply();
    }

    /** 悬浮窗记住的位置（MIN_VALUE 表示未设置） */
    public static int posX(Context c) {
        return sp(c).getInt(K_POSX, Integer.MIN_VALUE);
    }

    public static int posY(Context c) {
        return sp(c).getInt(K_POSY, Integer.MIN_VALUE);
    }

    public static void setPos(Context c, int x, int y) {
        sp(c).edit().putInt(K_POSX, x).putInt(K_POSY, y).apply();
    }

    public static void setCustomColors(Context c, int c0, int c1, int c2) {
        sp(c).edit().putInt(K_C0, c0).putInt(K_C1, c1).putInt(K_C2, c2).apply();
    }

    public static int recRes(Context c) {
        return sp(c).getInt(K_REC_RES, 0);
    }

    public static void setRecRes(Context c, int v) {
        sp(c).edit().putInt(K_REC_RES, v).apply();
    }

    public static int recFps(Context c) {
        return sp(c).getInt(K_REC_FPS, 1);
    }

    public static void setRecFps(Context c, int v) {
        sp(c).edit().putInt(K_REC_FPS, v).apply();
    }

    public static int recBr(Context c) {
        return sp(c).getInt(K_REC_BR, 1);
    }

    public static void setRecBr(Context c, int v) {
        sp(c).edit().putInt(K_REC_BR, v).apply();
    }

    public static int vizSmooth(Context c) {
        return sp(c).getInt(K_SMOOTH, 1);
    }

    public static void setVizSmooth(Context c, int v) {
        sp(c).edit().putInt(K_SMOOTH, v).apply();
    }

    /** 平滑档位 → 时间常数(ms) */
    public static float vizSmoothTau(Context c) {
        return smoothTauOf(vizSmooth(c));
    }

    public static float smoothTauOf(int idx) {
        return idx <= 0 ? 16f : idx == 1 ? 30f : 52f;
    }

    public static int vizHz(Context c) {
        return sp(c).getInt(K_VIZ_HZ, 0);
    }

    public static void setVizHz(Context c, int v) {
        sp(c).edit().putInt(K_VIZ_HZ, v).apply();
    }

    /** 档位 → 实际帧率（0 表示跟随屏幕刷新） */
    public static int vizHzValue(int idx) {
        return idx <= 0 ? 0 : idx == 1 ? 30 : idx == 2 ? 60 : 120;
    }

    /** 状态栏实时卡片总开关（默认开） */
    public static boolean liveCard(Context c) {
        return sp(c).getBoolean(K_LIVE_CARD, true);
    }

    public static void setLiveCard(Context c, boolean v) {
        sp(c).edit().putBoolean(K_LIVE_CARD, v).apply();
    }

    /** 未监听时也允许上岛（默认关，只在监听期间显示） */
    public static boolean liveWhenIdle(Context c) {
        return sp(c).getBoolean(K_LIVE_IDLE, false);
    }

    public static void setLiveWhenIdle(Context c, boolean v) {
        sp(c).edit().putBoolean(K_LIVE_IDLE, v).apply();
    }

    /** 是否已经讲过"上岛需要什么条件"（只讲一次，避免每次打开都弹） */
    public static boolean liveTipShown(Context c) {
        return sp(c).getBoolean(K_LIVE_TIP, false);
    }

    public static void setLiveTipShown(Context c, boolean v) {
        sp(c).edit().putBoolean(K_LIVE_TIP, v).apply();
    }

    /** 胶囊内容模式：0=BPM 1=音名 2=dB 3=歌名 */
    public static int liveMode(Context c) {
        return sp(c).getInt(K_LIVE_MODE, 0);
    }

    public static void setLiveMode(Context c, int v) {
        sp(c).edit().putInt(K_LIVE_MODE, v).apply();
    }

    /** 胶囊歌名是否用完整形式（true=详细，false=简略中间省略） */
    public static boolean nameFull(Context c) {
        return sp(c).getBoolean(K_NAME_FULL, false);
    }

    public static void setNameFull(Context c, boolean v) {
        sp(c).edit().putBoolean(K_NAME_FULL, v).apply();
    }

    public static String nameStyleName(boolean full) {
        return full ? "详细" : "简略";
    }

    /** 刷视频时是否自动隐藏实时卡片（默认开） */
    public static boolean hideOnVideo(Context c) {
        return sp(c).getBoolean(K_HIDE_VIDEO, true);
    }

    public static void setHideOnVideo(Context c, boolean v) {
        sp(c).edit().putBoolean(K_HIDE_VIDEO, v).apply();
    }

    public static String liveModeName(int idx) {
        switch (idx) {
            case 1:
                return "音名";
            case 2:
                return "电平";
            case 3:
                return "歌名";
            default:
                return "BPM";
        }
    }
}
