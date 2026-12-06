package com.operit.audioviz;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 手动授权面板：与主界面同一套深色圆角卡 + 项目自带按钮。
 * 四项权限的确认页仍由系统弹出（Android 限制），这里只负责入口与状态展示。
 */
public class AuthDialog extends Dialog {

    public interface Callbacks {
        void onOverlay();

        void onMic();

        void onNotif();

        void onNls();

        void onRefresh();
    }

    private final Palette palette;
    private final boolean overlayOk, recordOk, notifOk, nlsOk, nlsAlive;
    private final Callbacks callbacks;

    public AuthDialog(Context ctx, Palette palette,
                      boolean overlayOk, boolean recordOk, boolean notifOk,
                      boolean nlsOk, boolean nlsAlive, Callbacks callbacks) {
        super(ctx);
        this.palette = palette == null ? Palette.NEON : palette;
        this.overlayOk = overlayOk;
        this.recordOk = recordOk;
        this.notifOk = notifOk;
        this.nlsOk = nlsOk;
        this.nlsAlive = nlsAlive;
        this.callbacks = callbacks;
        build(ctx);
    }

    private float dp(float v) {
        return v * getContext().getResources().getDisplayMetrics().density;
    }

    private void build(Context ctx) {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(18), (int) dp(18), (int) dp(18), (int) dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0D1018);
        bg.setCornerRadius(dp(24));
        bg.setStroke((int) dp(1), 0x22FFFFFF);
        root.setBackground(bg);

        TextView title = new TextView(ctx);
        title.setText("手动授权");
        title.setTextColor(0xFFF2F5FF);
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(ctx);
        sub.setText("逐项开启；点一行会跳到系统确认页");
        sub.setTextColor(0xFF8A93B2);
        sub.setTextSize(10.5f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) dp(5);
        sub.setLayoutParams(slp);
        root.addView(sub);

        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = (int) dp(12);
        list.setLayoutParams(llp);
        root.addView(list);

        addRow(ctx, list, "悬浮窗权限", overlayOk ? "已开启" : "未开启",
                overlayOk, overlayOk ? "已开启" : "去开启 ›",
                callbacks == null ? null : callbacks::onOverlay);
        divider(ctx, list);
        addRow(ctx, list, "麦克风权限", recordOk ? "已开启" : "未开启",
                recordOk, recordOk ? "已开启" : "去开启 ›",
                callbacks == null ? null : callbacks::onMic);
        divider(ctx, list);
        addRow(ctx, list, "通知权限", notifOk ? "已开启" : "未开启",
                notifOk, notifOk ? "已开启" : "去开启 ›",
                callbacks == null ? null : callbacks::onNotif);
        divider(ctx, list);
        String nlsDesc;
        String nlsAction;
        if (!nlsOk) {
            nlsDesc = "未开启";
            nlsAction = "去开启 ›";
        } else if (!nlsAlive) {
            nlsDesc = "设置已开，服务连接中…";
            nlsAction = "重连 ›";
        } else {
            nlsDesc = "已连接";
            nlsAction = "已开启";
        }
        addRow(ctx, list, "通知使用权", nlsDesc, nlsOk && nlsAlive, nlsAction,
                callbacks == null ? null : callbacks::onNls);

        TextView note = new TextView(ctx);
        note.setText("悬浮窗 / 录音 / 通知 / 通知使用权 的确认页属于系统，应用无法自绘；"
                + "这里只负责把你送到对应开关。");
        note.setTextColor(0xFF5F6885);
        note.setTextSize(9.5f);
        note.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = (int) dp(12);
        note.setLayoutParams(nlp);
        root.addView(note);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(44));
        blp.topMargin = (int) dp(16);
        btnRow.setLayoutParams(blp);

        GhostButton close = new GhostButton(ctx, null);
        close.setLayoutParams(new LinearLayout.LayoutParams(0, (int) dp(44), 1f));
        close.setLabel("关闭");
        close.setPalette(palette);
        close.setOnClickListener(v -> dismiss());
        btnRow.addView(close);

        GradientButton refresh = new GradientButton(ctx, null);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, (int) dp(44), 1f);
        rlp.leftMargin = (int) dp(10);
        refresh.setLayoutParams(rlp);
        refresh.setLabel("重新检查");
        refresh.setPalette(palette);
        refresh.setOnClickListener(v -> {
            dismiss();
            if (callbacks != null) callbacks.onRefresh();
        });
        btnRow.addView(refresh);
        root.addView(btnRow);

        setContentView(root);
        setCanceledOnTouchOutside(true);
    }

    private void addRow(Context ctx, LinearLayout parent, String name, String desc,
                        boolean ok, String action, Runnable onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) dp(11), 0, (int) dp(11));
        row.setClickable(true);
        row.setOnClickListener(v -> {
            dismiss();
            if (onClick != null) onClick.run();
        });

        View dot = new View(ctx);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(ok ? palette.c0 : 0xFFFFB020);
        dot.setBackground(d);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams((int) dp(7), (int) dp(7));
        dlp.rightMargin = (int) dp(9);
        dot.setLayoutParams(dlp);
        row.addView(dot);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvName = new TextView(ctx);
        tvName.setText(name);
        tvName.setTextColor(0xFFE6ECFA);
        tvName.setTextSize(12.5f);
        texts.addView(tvName);

        TextView tvDesc = new TextView(ctx);
        tvDesc.setText(desc);
        tvDesc.setTextColor(ok ? 0xFF6FCFB8 : 0xFF8A93B2);
        tvDesc.setTextSize(9.5f);
        texts.addView(tvDesc);
        row.addView(texts);

        TextView tvAction = new TextView(ctx);
        tvAction.setText(action);
        tvAction.setTextColor(ok ? 0xFF6B7490 : palette.c0);
        tvAction.setTextSize(10.5f);
        row.addView(tvAction);

        parent.addView(row);
    }

    private void divider(Context ctx, LinearLayout parent) {
        View v = new View(ctx);
        v.setBackgroundColor(0x14FFFFFF);
        parent.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, (int) dp(0.6f))));
    }

    @Override
    protected void onStart() {
        super.onStart();
        Window w = getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        int width = (int) (getContext().getResources()
                .getDisplayMetrics().widthPixels * 0.88f);
        w.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
    }
}
