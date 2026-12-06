package com.operit.audioviz;

import android.content.Intent;
import android.service.notification.NotificationListenerService;
import android.util.Log;

/**
 * 只为拿到"通知使用权"而存在的空 Service。
 *
 * 权限是 MediaSessionManager.getActiveSessions() 的前置条件；这里不读通知内容，
 * 也不做任何通知拦截。系统绑定它之后立刻把控制权交给 MediaWatcher。
 */
public class MediaWatcherService extends NotificationListenerService {
    private static final String TAG = "AuroraViz";
    /** 监听服务连接状态变化：界面收到后立刻刷新四项状态 */
    public static final String ACTION_NLS_STATE = "com.operit.audioviz.NLS_STATE";
    /** 监听服务是否真的被系统连上（用于区分"设置里有、实际没连"的僵尸绑定） */
    private static volatile boolean connected = false;
    public static boolean isConnected() {
        return connected;
    }
    private void notifyState() {
        try {
            sendBroadcast(new Intent(ACTION_NLS_STATE).setPackage(getPackageName()));
        } catch (Throwable ignored) {
        }
    }
    @Override
    public void onListenerConnected() {
        connected = true;
        notifyState();
        Log.i(TAG, "nls connected");
        try {
            MediaWatcher.get().attach(this);
        } catch (Throwable t) {
            Log.i(TAG, "nls attach fail " + t);
        }
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
        notifyState();
        Log.i(TAG, "nls disconnected");
        MediaWatcher.get().detach();
    }

    @Override
    public void onDestroy() {
        connected = false;
        notifyState();
        MediaWatcher.get().detach();
        super.onDestroy();
    }
}