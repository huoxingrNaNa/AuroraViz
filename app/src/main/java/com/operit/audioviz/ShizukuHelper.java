package com.operit.audioviz;

import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

/**
 * Shizuku 辅助：一键授予悬浮窗/录音/通知权限（省去手动点设置），
 * 通过 Shizuku 的 shell 身份执行 appops / pm 命令。
 */
public final class ShizukuHelper {

    private static Method newProcess;

    private ShizukuHelper() {
    }

    public static boolean isAvailable() {
        try {
            return Shizuku.pingBinder() && Shizuku.getVersion() >= 11;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return isAvailable()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean shouldShowRequestPermissionRationale() {
        try {
            return isAvailable() && Shizuku.shouldShowRequestPermissionRationale();
        } catch (Throwable t) {
            return false;
        }
    }

    public static void requestPermission(int requestCode) {
        try {
            Shizuku.requestPermission(requestCode);
        } catch (Throwable ignored) {
        }
    }

    public static void addPermissionListener(Shizuku.OnRequestPermissionResultListener l) {
        try {
            Shizuku.addRequestPermissionResultListener(l);
        } catch (Throwable ignored) {
        }
    }

    public static void removePermissionListener(Shizuku.OnRequestPermissionResultListener l) {
        try {
            Shizuku.removeRequestPermissionResultListener(l);
        } catch (Throwable ignored) {
        }
    }

    /** shell 命令默认超时：命令卡住时不能把调用线程一直占着 */
    private static final long SHELL_TIMEOUT_MS = 8000L;

    /** 以 shell 身份执行命令，返回输出（失败/超时返回 ERR: 开头的信息） */
    public static String shell(String cmd) {
        return shell(cmd, SHELL_TIMEOUT_MS);
    }

    /** 带超时的版本：超时后销毁进程，返回 "ERR:timeout" */
    public static String shell(String cmd, long timeoutMs) {
        Process p = null;
        try {
            if (newProcess == null) {
                Method m = Shizuku.class.getDeclaredMethod(
                        "newProcess", String[].class, String[].class, String.class);
                m.setAccessible(true);
                newProcess = m;
            }
            // exec 2>&1：把 stderr 也并进 stdout，否则命令失败时我们读不到原因
            p = (Process) newProcess.invoke(null,
                    new String[]{"sh", "-c", "exec 2>&1; " + cmd}, null, null);
            if (p == null) return "ERR:null process";
            final Process fp = p;
            final StringBuffer sb = new StringBuffer();
            // 输出必须有人读，否则管道写满后命令会自己卡住。放到独立线程里读。
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(fp.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                } catch (Throwable ignored) {
                }
            }, "shizuku-shell-read");
            reader.setDaemon(true);
            reader.start();
            // 注意：不能用 Process.waitFor(timeout, unit)。
            // Shizuku 的远程进程在“还没退出”时，exitValue() 抛的是
            // IllegalArgumentException("process hasn't exited")，
            // 而 JDK/Android 的默认 waitFor(timeout) 只捕获
            // IllegalThreadStateException，异常会直接冒出来——
            // 结果是每条命令都被当成失败（重连通知监听就是这么失效的）。
            // 自己轮询，两种异常都当作“还没退出”。
            boolean done = false;
            long deadline = System.currentTimeMillis() + Math.max(1000L, timeoutMs);
            while (System.currentTimeMillis() < deadline) {
                try {
                    p.exitValue();
                    done = true;
                    break;
                } catch (Throwable notYet) {
                    // 还在跑
                }
                if (!reader.isAlive()) break;   // 输出流已关闭：进程基本结束了
                try {
                    Thread.sleep(20L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (!done) {
                try {
                    p.exitValue();
                    done = true;
                } catch (Throwable ignored) {
                }
            }
            if (!done) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
                reader.join(300L);
                String got = sb.toString().trim();
                return got.isEmpty() ? "ERR:timeout" : got + "\nERR:timeout";
            }
            reader.join(300L);
            return sb.toString().trim();
        } catch (Throwable t) {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
            return "ERR:" + t;
        }
    }

    /** 本应用的通知监听组件（cmd notification 需要 pkg/class 形式） */
    private static String nlsComponent(Context ctx) {
        return ctx.getPackageName() + "/" + MediaWatcherService.class.getName();
    }

    /** 通知使用权是否已包含本应用（读 Secure 设置，普通应用即可读取） */
    public static boolean hasNotificationListener(Context ctx) {
        try {
            String v = Settings.Secure.getString(ctx.getContentResolver(),
                    "enabled_notification_listeners");
            if (v == null || v.isEmpty()) return false;
            String me = nlsComponent(ctx);
            for (String s : v.split(":")) {
                if (s.equalsIgnoreCase(me)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 一键授权：悬浮窗 + 录音 + 通知 + 通知使用权（上岛依赖） */
    public static String grantAll(Context ctx) {
        return grantAll(ctx, true);
    }
    /**
     * @param rebindNls 是否强制解绑再绑定通知使用权。
     *                  已确认监听服务连上时传 false，避免状态栏胶囊被无谓地闪断。
     */
    public static String grantAll(Context ctx, boolean rebindNls) {
        String pkg = ctx.getPackageName();
        StringBuilder log = new StringBuilder();
        log.append(shell("appops set " + pkg + " SYSTEM_ALERT_WINDOW allow")).append('\n');
        log.append(shell("pm grant " + pkg + " android.permission.RECORD_AUDIO")).append('\n');
        log.append(shell("pm grant " + pkg + " android.permission.POST_NOTIFICATIONS")).append('\n');
        // 通知使用权：仅当需要修复“设置里显示已授权、但监听服务实际没连上”的
        // 僵尸绑定时才解绑重绑；正常情况直接跳过，避免打断已连上的监听。
        String c = nlsComponent(ctx);
        if (rebindNls) {
            log.append(shell("cmd notification disallow_listener " + c
                    + "; sleep 1; cmd notification allow_listener " + c)).append('\n');
        }
        // 命令返回不代表真的写进去了，回查系统设置确认（最多等 5 秒）
        String chk = shell("ok=0; for i in 1 2 3 4 5; do "
                + "if settings get secure enabled_notification_listeners | grep -q '" + c + "'; "
                + "then ok=1; break; fi; sleep 1; done; "
                + "if [ \"$ok\" = 1 ]; then echo NLS_OK; "
                + "else echo NLS_FAIL; fi");
        log.append(chk);
        return log.toString().trim();
    }

    /** 撤销悬浮窗权限（调试用） */
    public static String revokeOverlay(Context ctx) {
        return shell("appops set " + ctx.getPackageName() + " SYSTEM_ALERT_WINDOW deny");
    }
}