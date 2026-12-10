# Aurora Viz

[简体中文](README.md) | [English](README.en.md)

[![release](https://img.shields.io/github/v/release/huoxingrNaNa/AuroraViz?label=release&color=orange)](https://github.com/huoxingrNaNa/AuroraViz/releases/latest)
[![docs](https://img.shields.io/badge/docs-GitHub%20Pages-2ea44f)](https://huoxingrnana.github.io/AuroraViz/)
[![license](https://img.shields.io/github/license/huoxingrNaNa/AuroraViz?label=license&color=orange)](https://github.com/huoxingrNaNa/AuroraViz/blob/main/LICENSE)

Android 音频可视化应用：**悬浮窗 + 应用内双通道显示**，纯 Java 原生 Canvas 绘制，无第三方图形库。
> 版本：v8.10.13 (versionCode 229) · minSdk 26 / targetSdk 36 · 单 APK 约 163 KB

<img src="docs/screenshot.jpg" width="340" alt="截图">

---

## 功能

### 可视化

| 项目 | 说明 |
|---|---|
| 6 种模式 | 柱状（带 dB 纵轴）、示波（零轴网格）、环形 96 柱、三层径向波形、64 点粒子云、56 瓣极坐标圆盘 |
| 7 套配色 | 霓虹 / 银色 / 彩虹 / 海洋 / 日落 / 极简 / 自定义 |
| 自定义调色 | HSV 色域板 + 色相条 + 三节点渐变（起始/中间/结束），实时预览 |
| 峰值弹道 | 参考 `audioMotion-analyzer` 默认值：hold 500 ms + fade 750 ms，纯时间驱动，与帧率/灵敏度解耦 |
| 峰值样式 | 发光粒子 / 细线 / 关闭，三态可选 |
| 待机动画 | 四层正弦合成 + 呼吸动画，可开关 |
| 纵轴 | 0 / -16 / -32 / -48 dB 刻度与网格 |
| **全屏预览** | 点预览区（或左上角「全屏」）隐藏系统栏铺满整屏；支持横屏（退出时自动转回竖屏）；全屏期间自动屏幕常亮，并把悬浮窗临时收起，退出后连同原位置一起还原（不改动「显示悬浮窗」开关）；轻触画面 / 返回键退出 |
| **本地预设** | 把模式 + 配色 + 灵敏度 + 平滑 + 双声道 + 峰值 + 帧率存成一条预设，一键切回；当前生效的那条会高亮，长按删除（自绘深色确认框，不是系统弹窗），上限 20 条，纯本地 `SharedPreferences` |

### 音频

| 项目 | 说明 |
|---|---|
| 麦克风 | `AudioRecord` + Hann 窗 FFT（2048 点），48 对数频带 40–16000 Hz，192 点波形 |
| 系统音频 | `AudioPlaybackCapture`（Android 10+），支持 Android 14 的「整个屏幕 / 单个应用」选择 |
| 平滑 | 快攻慢释（0.75 / 0.87），线程私有缓冲，每帧仅加锁一次 |
| 节拍检测 | 低频能量超过滑动均值 1.25 倍且间隔 > 180 ms |

### 悬浮窗

- 拖动移动、**位置记忆**（下次启动直接回到原位，带屏幕边界 clamp）
- 双击切换模式
- **双指捏合缩放**浮窗尺寸（160–660 dp，松手落盘）
- **长按隐藏**浮窗（不打断监听）
- **透明度** 25%–100% 实时可调
- **透明背景**：不画卡片底色，只留波形悬浮在桌面
- 右上角 ✕ **只隐藏浮窗、监听继续**
- 独立于监听的开关：可以只在应用内看可视化
- 实时诊断行：`N 帧 · 电平 X dB · 静音 Y s`，用于区分「0 帧（应用禁止被录制）」与「有帧但静音」

### 导出页面

主界面「导出可视化视频…」进入独立页面（`ExportActivity`）：

- **导入本地音频**（mp3 / wav / flac / m4a / ogg）：`MediaExtractor` + `MediaCodec` 解码 → `AudioTrack` 播放 → PCM 实时喂给 `AudioEngine` 做频谱分析
- 预览区实时显示当前模式与配色
- 时长可选 **15 / 30 / 60 秒 / 整首**（整首最长按 600 秒截断）
- 「导出时静音播放」：不发声，只渲染画面
- 不选文件时也可以直接录当前监听画面（此时画面与音轨都取自当前监听源）

可调输出参数：

| 项 | 可选值 |
|---|---|
| 分辨率 | 720p（1280×720）· 1080p（1920×1080） |
| 帧率 | 30 · 50 · 60 fps |
| 码率 | 8 · 12 · 20 Mbps（H.264，VBR） |
| 平滑度 | 紧凑 · 标准 · 柔和（`VideoRecorder.setSmoothTau`） |
| 音轨 | 恒开，AAC-LC 混流（`AacEncoder`） |

音轨来自两条路径之一，都能带上：

- **选了文件** → 文件解码出的 PCM（`FileAudioPlayer.PcmListener` 直接 tee 给 `VideoRecorder.feedPcm`），与原曲同步
- **没选文件** → 当前监听源的实时 PCM（`AudioEngine.setPcmSink`），麦克风或系统音频

导出结束时界面会显示 **含音轨 / 无音轨**：没声音通常是因为监听源被目标应用禁止录制（见「已知限制」），或未开监听只录到待机动画。

输出到公共目录：

```
/sdcard/Movies/AuroraViz/aurora_yyyyMMdd_HHmmss.mp4
```

- Android 10+ 通过 MediaStore 写入，相册可见
- 录制中按钮显示剩余秒数，再次点击可提前结束（已录部分仍是完整可播文件）
- 管线：独立 `VisualizerView` → `Bitmap`(Canvas) → `GlBlitter`(OpenGL ES) → `MediaCodec` 输入 Surface → `MediaMuxer`
- 说明：MediaCodec 的输入 Surface **不能 `lockCanvas`**，必须走 GL；画面与界面上的实例分离，互不干扰

---

## 构建

环境要求：JDK 17、Gradle 8.9、Android SDK Platform 34、Build-Tools 34.0.0。

```bash
# 若 Gradle 无法自启 aapt2 daemon，需要显式指定 SDK 内的二进制
echo "android.aapt2FromMavenOverride=$ANDROID_HOME/build-tools/34.0.0/aapt2" >> gradle.properties

./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

安装：

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/av.apk
adb shell pm install -r /data/local/tmp/av.apk
```

> 直接 `adb install` 到 `/sdcard` 路径在部分设备上会因 FUSE 上下文报错，建议先 push 到 `/data/local/tmp`。

---

## 权限

| 权限 | 用途 |
|---|---|
| `RECORD_AUDIO` | 麦克风拾音 / 音频回放捕获 |
| `SYSTEM_ALERT_WINDOW` | 悬浮窗 |
| `FOREGROUND_SERVICE` + `MICROPHONE` / `MEDIA_PROJECTION` | 前台服务持续监听 |
| `POST_NOTIFICATIONS` | 常驻通知（Android 13+） |
| `WAKE_LOCK` | 息屏时保持采集 |
| `moe.shizuku.manager.permission.API_V23` | Shizuku 一键授权（可选） |

「一键授权（Shizuku）」会执行：

```sh
appops set <pkg> SYSTEM_ALERT_WINDOW allow
pm grant <pkg> android.permission.RECORD_AUDIO
pm grant <pkg> android.permission.POST_NOTIFICATIONS
# 通知使用权（上岛依赖）：先解绑再绑定，顺带修掉"设置里已授权但服务没连上"的僵尸绑定
cmd notification disallow_listener <pkg>/<pkg>.MediaWatcherService
cmd notification allow_listener    <pkg>/<pkg>.MediaWatcherService
```

授权后 App 会回查系统设置确认结果；失败时提示区会说明该去哪里手动开。

---

## 已知限制

**系统音频捕获无法录制「禁止被录音」的应用。**

若目标应用在 manifest 中声明 `android:allowAudioPlaybackCapture="false"`（国内主流音乐 App 普遍如此），系统层不会输出任何音频帧，UI 会显示 `0 帧` 并给出提示。这是 Android 平台的 DRM 级限制，Shizuku / adb / 重装都无法绕过，需要 root + `REMOTE_SUBMIX`。

区分方法看诊断行：

| 诊断读数 | 含义 |
|---|---|
| `0 帧 · 电平 -∞ dB` | 目标应用禁止被录制（系统级拒绝） |
| `669 帧 · 电平 -15 dB · 静音 0.0s` | 捕获正常 |

**导出音轨依赖音频源本身有声**。音轨已实现（PCM tee → `AacEncoder` → `MediaMuxer` 混流），但若监听源被目标应用禁止录制（上一条限制），导出的文件就只有画面；导出结束时界面会明确写「无音轨」，不会静默留下一段无声视频。

---

## 系统与兼容性

| 项 | 要求 |
|---|---|
| 最低系统 | Android 8.0（API 26） |
| 编译 / 目标 | compileSdk 36 · targetSdk 36 |
| 状态栏实时卡片（「上岛」） | **Android 16（API 36）及以上，且厂商实现了实时通知** |
| 实测环境 | 一加 PLQ110 · ColorOS V16.0.0（Android 16 / SDK 36） |

### 「上岛」到底是什么条件

App 只是发起请求，是否显示成胶囊/卡片由系统决定。代码侧满足的条件：

- 声明并持有 `POST_PROMOTED_NOTIFICATIONS`（targetSdk 36 时普通权限，安装即有）
- 常驻通知带 `extras.putBoolean("android.requestPromotedOngoing", true)`
- `setOngoing(true)` + `setOnlyAlertOnce(true)` + `setShowWhen(false)`
- 只允许的样式（本项目用 `BigTextStyle`），且**不能** `setColorized(true)`
- 胶囊上的短文本用 `setShortCriticalText()`，实际只显示 7 个字符以内

系统侧还必须开着「流体云 / 实时活动」总开关（ColorOS：设置 › 通知与状态栏）。**这是用户级开关，App 无权也无法代开**，只能在检测到未开时提示。

### 已测 / 未测

| 环境 | 表现 |
|---|---|
| ColorOS 16（Android 16，一加 PLQ110） | ✅ 已实测上岛：胶囊 + 展开卡片均正常，`PROMOTED_ONGOING` 标志稳定 |
| 其他厂商 Android 16（HyperOS / OriginOS / MagicOS / One UI 等） | ⚠️ **未实测**。只要厂商遵循同一套 API，理论上同样生效 |
| Android 15 及以下 | ❌ 无该 API。「状态栏实时卡片」开关不起作用，通知仍照常留在通知栏，前台服务与悬浮窗不受影响 |
| 系统关闭流体云总开关 | ❌ 上岛失败，App 在提示区给出具体原因 |
| HarmonyOS 4.2（Android 12 基线，Mate40 Pro NOH-AL10） | ⚠️ 外部反馈实测：**没有系统级实况窗**，「状态栏实时卡片」只表现为通知栏里的常驻通知（卡片内容与关闭按钮正常）；该机帧率被 ROM 限制在 60Hz |

> App 内的「状态栏实时卡片」下面会按本机能力显示一行说明：低于 Android 16 时明确写出「胶囊通常需要 16+，本开关仍会显示常驻通知卡片」，首次打开还会弹一次说明。这里刻意把**卡片**（常驻通知，任何系统都能用）和**上岛**（状态栏胶囊／实况窗，需要系统支持）分开讲，并且用「通常」「以实际显示为准」而不是断言不支持——因为国产 ROM 可能有自己的实现路径（例如 HarmonyOS 的实况窗）。

> 一点经验：通知使用权"设置里显示已授权"不等监听服务真的连上。这类僵尸绑定要用 `cmd notification disallow_listener` + `allow_listener` 解绑重绑才能恢复。App 内已做了自动处理：软重绑（`requestRebind`）失败一次后，若有 Shizuku 就自动升级为强制解绑重绑，实测约 9 秒恢复。

### 刷新率：应用内的「限帧」不等于「申请高刷」

应用里的「刷新率」档位只控制了 `VisualizerView` 自己的重绘节奏（`postInvalidateDelayed` 的间隔），并没有向系统要过高刷新率——全项目原本没有用过 `WindowManager.LayoutParams.preferredRefreshRate`。后果是：如果 ROM 把普通应用按 60Hz 喂（部分华为机型就是这样），选「自动」或「120」都还是 60Hz。

`Refresh.java` 补上了这一层：`preferredRefreshRate` 按档位设置，「自动」取 `Display.getSupportedModes()` 里的最高值，超出屏幕能力时回落；接入点是 Activity 窗口、悬浮窗 `WindowManager.LayoutParams`、导出页预览。注意这是**偏好值**，系统仍可忽略，所以只能提示、不能保证。

### 为什么有些 ColorOS 机型摸一下就 120、松手就 60

实测（ColorOS / 面板 1272×2800，支持 60–165Hz）得到的结论，写在这里省得后人再查一遍：

- `dumpsys window` 里有一行 **`frameRateBoostOnTouch=true`**——「触摸才升档」不是猜测，是窗口管理器里的一个显式策略。
- `dumpsys SurfaceFlinger --latency <layer>` 输出的首行是 vsync 周期（ns）：`8333333` = 120Hz、`16666667` = 60Hz。用它当探针，可以逐秒看系统有没有降档。
- 这个策略下，普通界面也只维持约 4 秒 120Hz，之后回落 60Hz；手指一滑立刻回到 120Hz。
- 全屏、横屏、沉浸态、`appCategory` 分类**都不是变量**：隐藏系统栏开/关、横屏开/关、`appCategory="audio"` 实测均无差别。
- 想靠系统设置强行锁死也没用，以下全部实测无效或只能撑几秒：
  `LayoutParams.preferredRefreshRate`、`View.setRequestedFrameRate`（API 34+）、
  `LayoutParams.preferredDisplayModeId`（能切显示模式，出帧仍 60）、
  `Settings.System.min_refresh_rate`（15 秒后钉死 60）、
  `peak` + `min` + `user_refresh_rate` 同写 120（每 5 秒一波 120，其余 60）。
- 结论：这是 ROM 的策略，App 侧没有合法手段常驻高刷（伪造触摸需要 `INJECT_EVENTS`，属系统级权限）。**面板跑 60Hz 时 App 输出 60fps 就是满帧**，不是掉帧，只是没有 120Hz 的顺滑感。

> 顺带一个经验：应用内的「刷新率」档位是**限帧**（控制自己重绘节奏），和「向系统申请高刷」是两件事，别混为一谈。

---

## 待实测清单

以下项目**尚未在真机上验证过**，都属"能用但没测全"，欢迎反馈：

| 分类 | 待测项 |
|---|---|
| 上岛 | 非 ColorOS 的 Android 16 机型（HyperOS / OriginOS / MagicOS / One UI）是否上岛；各厂商对 `setShortCriticalText` 的截断规则 |
| 上岛 | 总开关从关到开的过程中，自检提示能否正确消失 |
| 场景 | 分屏 / 小窗 / 游戏空间下卡片是否继续显示；息屏后是否仍在更新 |
| 场景 | 蓝牙耳机切换、来电打断、多个播放器抢音频焦点时的卡片与读数表现 |
| 场景 | 应用分身（多用户）下的隐藏判定：目前只在 B 站分身上验证过，其他 App 分身未测 |
| 稳定性 | 连续数小时监听的内存与耗电；被系统回收后前台服务与通知能否自动恢复 |
| 采集 | 「禁止被录音」应用的完整清单：目前只确认国内主流音乐 App 全部拒绝 |
| 授权 | Shizuku 服务重启／授权被撤销后，一键授权与自检提示能否正确引导 |
| 导出 | 各分辨率 / 帧率组合的音视频同步；超长音频（> 30 min）导出稳定性 |
| 兼容 | Android 8–15 上各界面与权限流程（尤其 13 以下的 `POST_NOTIFICATIONS` 缺失场景） |

以上项目都欢迎上报：请用 **[兼容性反馈](../../issues/new?template=compat_report.yml)** 模板，
里面固定了机型、ROM 版本、Android / API、是否上岛、流体云总开关状态、提示区原文这六项，填齐一次就能定位。

---

## 代码结构

```
app/src/main/java/com/operit/audioviz/
├── MainActivity.java        设置界面：模式/配色/调色器/灵敏度/尺寸/开关
├── OverlayService.java      前台服务：悬浮窗 + AudioEngine 生命周期
├── MediaWatcher.java        读当前播放器（媒体会话 / 分身通知 / Shizuku 读前台应用）
├── MediaWatcherService.java NotificationListenerService：通知使用权入口，驱动 MediaWatcher
├── TextCard.java            状态栏实时卡片（Android 16 promoted ongoing notification）
├── ShizukuHelper.java       Shizuku 一键授权（悬浮窗 / 录音 / 通知 / 通知使用权）
├── AudioAnalysis.java       响度 / 峰值 / BPM / 音高 / 削波判定
├── AudioEngine.java         录音、FFT、频带/波形输出（单例）
├── VisualizerView.java      全部绘制：6 种模式 + 纵轴 + 峰值弹道 + 待机动画
├── Prefs.java               偏好读写
├── Scheme.java              调色板 → 实际颜色（自定义配色解析）
├── Palette.java / Style.java 配色与模式枚举
├── ChipView.java            胶囊选择按钮（渐变填充 + 纯色描边，双 Paint 分离）
├── GradientButton.java      主按钮（渐变 + 顶部高光 + 外发光）
├── GhostButton.java         次级按钮
├── SwatchView.java          圆形主题色块
├── SatValView.java          HSV 色域板
├── HueBar.java              色相条
├── ColorPickerDialog.java   三节点自定义调色面板
├── ExportActivity.java      导出页面：导入音频 / 时长选择 / 预览 / 导出
├── FileAudioPlayer.java     本地音频解码 + 播放 + PCM 实时喂给 AudioEngine
├── GlBlitter.java           OpenGL ES 桥：Bitmap → MediaCodec 输入 Surface
└── VideoRecorder.java       录制导出：独立 View → Bitmap → GL → H.264 → MP4（公共 Movies 目录）
```

### 一个值得记录的坑

`Paint.setColor()` 会同时设置 Paint 自身的 alpha，而 `setShader()` **不会重置** alpha，两者是**相乘**关系：

```java
paint.setColor(0x14FFFFFF);          // alpha = 20/255 ≈ 7.8%
paint.setShader(gradient);           // 渐变亮度被乘上 7.8% → 看起来是「发黑」
```

表现为「首帧正常、点一下就变黑」。项目内所有 `setShader(...)` 之前都强制 `setAlpha(255)`。

### 卡片图标：别直接借别人的 `Icon`

卡片右上角的图标优先用"正在播放的那个 App"的图标，这里有两个必须注意的点：

1. **不能把别家的 `ResourceIcon` 直接塞进自己的通知**。`Icon` 只是"某包某资源 ID"的引用，系统渲染时要在另一个进程/身份下去加载外部包资源，ColorOS 上会错位。正确做法是在自己进程里用该包的 `Resources` 把它画成位图，再用 `Icon.createWithBitmap()` 带出去。
2. **切换 App 时必须重算，取不到就置空**。旧代码只在匹配成功时覆盖 `playingIcon`，匹配不到就一直留着上一个 App 的图标——表现为"酷狗在播、卡片顶着网易云图标"。
3. 有些播放器**播放时根本不发通知**（如酷狗概念版，`dumpsys notification` 里查不到它的记录），此时退到用 `PackageManager.getApplicationIcon()` 拿启动图标，再取不到才用内置波形图标。

另外，ColorOS 流体云卡片的图标走的是 OPLUS 私有字段，而不是标准 `smallIcon`：

```
icon=Icon(typ=RESOURCE ...)                 ← 标准小图标
oplus_smallicon_use_app_icon=Boolean (true)
oplus_small_icon=Icon (Icon(typ=BITMAP ...)) ← 流体云实际渲染的图标
```

排查图标问题时，`dumpsys notification --noredact` 里要看 `oplus_small_icon` 这一行。

---

## 版本记录

| 版本 | 内容 |
|---|---|
| 1.0 | 首版：麦克风 + 系统音频捕获、4 种环形样式、悬浮窗 |
| 1.1 | 按参考项目重做 UI；移植环形/径向/粒子/圆盘 |
| 1.2 | 悬浮窗与应用内解耦；界面风格；银色/彩虹主题；纵向柱状 + 纵轴 |
| 1.3 | 修复柱状崩溃（待机合成值为负 → `pow(负数)` = NaN → 渐变坐标 NaN） |
| 1.5–1.7 | 峰值标记三态可选；改用像素间隙判据，修复低灵敏度闪烁 |
| 1.8 | 修复峰值样式标签与内部枚举错位（点「发光点」出现细线） |
| 1.9 | 峰值弹道改为时间驱动（hold 500 ms / fade 750 ms） |
| 2.0 | 待机不产生峰值；待机动画相位错开；布局重叠修复 |
| 2.1 | 自定义 HSV 调色（色域板 + 色相条 + 三节点渐变） |
| 2.2 | 实时诊断行（帧数 / 电平 / 静音时长） |
| 2.3 | 待机幅度提升、主题色块单行 7 个、按压反馈、待机动画开关 |
| 2.6 | **修复 Paint alpha 与 shader 相乘导致的「按钮变黑」**（13 处加固） |
| 2.7 | 峰值与柱共用 `pow(v,0.8)` 映射，光晕不跨柱（实测 179 点 0 异常） |
| 2.8 | **浮窗 ✕ 只隐藏不停止监听**，开关状态双向同步 |
| 3.0 | 浮窗增强：透明度、透明背景、位置记忆、双指缩放、长按隐藏；新增 MP4 录制导出 |
| 3.1 | 导出目录改为公共 `Movies/AuroraViz`（MediaStore，相册可见），不再写进 `Android/data` |
| 3.2 | 独立导出页面：导入本地音频渲染、时长 15/30/60/整首自选、静音渲染开关 |
| 3.6–3.8 | 两条导出路径都带音轨；立体声采集 + AAC 独立编码线程；720p / 12Mbps |
| 3.9 | VBR + High@4.1 + 50fps，画面更顺 |
| 4.0 | 导出参数可调（分辨率 / 帧率 / 码率）+ 监听状态提示 |
| 4.1 | 可视化按时间插值，修高帧率「抽帧」；画面平滑三档 |
| 4.2 | 修低频柱等高（中心频率插值）；可视化帧率四档 |
| 4.3 | 可视化帧率控件移出水平行，修布局被撑高 |
| 5.0–5.2 | 尝试瀑布频谱 / 表盘 / Bloom 辉光，效果不达预期后撤销 |
| 5.3 | 监听中可直接热切换音源（麦克风 / 系统音频） |
| 5.4 | 修复「正在切换音源」提示残留 |
| 5.5 | 新增「关于」页：版本、开源许可、免责、隐私、仓库地址 |
| 5.6 | 关于页与 README 补全许可证义务、第三方组件与免责条款 |
| 5.7 | 关于页新增「项目主页」入口；仓库 About 补上官网地址 |
| 5.8 | 高级设置新增「实时诊断」开关；诊断可区分「没在播放」与「应用禁止被录制」 |
| 5.9 | 修复实时诊断开关插入位置错误导致的布局空白 |
| 6.0 | 双声道可视化：左右声道各自 FFT，柱状/示波支持上下/左右/叠加三种布局 |
| 6.1 | 修复叠加模式递归绘制导致的 StackOverflowError（环形四样式） |
| 6.2 | 修复双声道布局 chip 选中态不亮（漏登记 applySelections） |
| 6.3 | 峰值重做：左右各自轨迹、光晕与下落按时间驱动 |
| 6.4 | 双声道整块仅在柱状/示波下出现，其余样式强制单声道 |
| 6.5 | 峰值自检：修抖动不断续期 hold、峰值未随节拍缩放两个问题 |
| 6.6–6.7 | 峰值参数回调；回退到 v6.2 的原始弹道（hold 500 ms + 750 ms 线性追平） |
| 6.8–6.9 | 加声道诊断日志（左右电平与差值），定位双声道差异过小 |
| 7.0–7.1 | 声道差异视觉增益 x2.5（以左右均值为中点），修复单声道下环形样式空白 |
| 7.2 | 自动灵敏度（AGC）+ 诊断行显示实时柱高百分比 |
| 7.3 | 悬浮窗三档预设尺寸（小/中/大）+ 松手吸附屏幕边缘 |
| 7.4–7.6 | 柱状底部频率轴带：标出 60 / 250 / 1k / 4k / 16k，与模式标签自动避让 |
| 7.7 | 声道诊断日志改为可开关（默认关闭）；频率轴带定稿 |
| 8.0–8.1 | 样式名尝试沿右边缘竖排（观感不佳，已撤销） |
| 8.2 | 样式名改为顶部居中横排；新增「悬浮窗样式标签」开关 |
| 8.3 | 浮窗标签上移到绘图框线之外 |
| 8.4 | 标签位置按宿主分开：应用内在右上（状态行下一行）、浮窗在顶部居中 |
| 8.5 | 修复关闭频率标注后浮窗标签落回右下、压住柱身与下层文字 |
| 8.6 | 新增响度表（RMS / 峰值 / 短时 LUFS）、节拍 BPM（带半速/倍速备选值）、音高音名与音分；修复 BPM 倍频误判、音高乱跳与边界伪峰、削波误报、停播后读数残留；诊断日志改为常开并支持一键导出分享 |
| 8.7 | 状态栏实时卡片接入 Android 16 的 promoted ongoing notification（ColorOS 流体云上岛）；刷视频自动隐藏改为三路判定（媒体会话 / 分身通知 / Shizuku 读前台应用）+ 15 秒宽限 + 即时撤卡，修掉分身场景下"空会话分支直接 return"导致判定全失效的根因；开关恢复系统原生外观并按状态着色（修 10 个开关关闭态不变色）；清理全部调试残留；修 `MediaWatcher.detach()` 静态单例泄漏；削波判定收紧到真实满刻度（连续 32 采样）；换用独立发布密钥签名 |
| 8.8 | Shizuku 一键授权新增「通知使用权」（先解绑再重绑，顺带修僵尸绑定），执行后回查系统设置确认结果，并让 `shell()` 捕获 stderr 以免失败被静默吞掉；新增上岛自检：通知使用权 / 监听是否真连上 / 通知权限 / `canPostPromotedNotifications()` 四项，只在有阻碍时提示原因（修掉读到设置旧缓存导致"授权成功却说没开"的误报） |
| 8.9 | 监听服务掉线自愈：`ensureConnected()` 首次用 `requestRebind()`，仍失败且有 Shizuku 时升级为强制解绑重绑（约 20 秒一轮，实测约 9 秒恢复），修掉 ColorOS 僵尸绑定导致所有播放器都读不到歌名的问题；卡片图标改为本地渲染位图 + 三级兜底（通知小图标 → 应用启动图标 → 内置波形），修掉"酷狗在播却显示网易云图标"（旧代码从不清理 `playingIcon`，且酷狗概念版播放时不发通知） |
| 8.9.1 | 「刷新率」档位补上向系统申请高刷（`preferredRefreshRate`，自动取屏幕最高、超能力回落），接入主界面/悬浮窗/导出预览，修掉部分 ROM 上"自动与 120 都只有 60Hz"；「状态栏实时卡片」下方按本机能力显示说明并在首次打开时弹一次提示，把"常驻通知卡片"与"上岛"的要求分开讲 |
| 8.9.2 | 文档与显示校正（无功能变更）：导出页参数补全为 720p/1080p · 30/50/60 fps · 8/12/20 Mbps · 平滑三档 · AAC 恒开，「已知限制」不再误写"导出不含音轨"（与 3.6–3.8 的记录自相矛盾）；「关于」页版本号去掉 XML 里的硬编码占位（运行时本来就读 `versionName`，占位文案一直停在 5.5） |
| 8.9.3 | 上岛自检提示改为**可自愈**：有阻碍时每 5 秒复检、最多 6 次（30 秒），畅通后自动撤掉自己写的那条提示（原来只在启动 1.5 秒后查一次、显示后永不更新，导致"启动瞬间还没连上"的红字永久残留在界面上）；文案压短并修正「一键授权」的因果——原来末尾接「没有 Shizuku 就到设置里…」，但没 Shizuku 时点按钮弹出的是悬浮窗权限说明，用户会被引到无关路径；官网 `docs/index.html` 的版本号与 APK 体积改为读取 GitHub 最新 Release 自动更新（失败保留静态值），并修正导出音轨那一行的措辞 |
| 8.10 | **全屏预览**：点预览区或左上角「全屏 ⤢」铺满整屏，隐藏系统栏（API 30+ 走 `WindowInsetsController`，26–29 退回 `systemUiFlags`）、支持横屏（退出自动转回竖屏、并延迟 380ms 撤层避免闪一帧）、期间强制屏幕常亮、自动把悬浮窗临时收起并在退出时**原样还原**（走独立 `ACTION_TEMP_OVERLAY`，不污染用户的「显示悬浮窗」开关）；**本地预设**：保存/应用/长按删除（上限 20 条，`SharedPreferences` 纯本地），当前生效的预设自动高亮，删除确认框换成自绘深色卡（`ConfirmDialog`，与取色器同一套视觉），顺带替换掉「关于『上岛』」的系统 `AlertDialog`；**两个绕坑开关**：「全屏隐藏系统栏」「全屏允许横屏」；**性能止损**：全屏时主预览只关自驱保持 VISIBLE（不可见视图会丢失窗口帧率投票）、待机动画压到 30fps（CPU 已 100℃ 的机器直接砍掉 3/4 绘制）、掉档重试最多 2 次后停止（避免 120/60 锯齿）；README 补充 ColorOS 触摸门控型高刷的完整实测结论 |

---

## 许可与声明

### 许可证

本项目以 **MIT License** 发布，全文见 [LICENSE](LICENSE)。

```
MIT License
Copyright (c) 2026 huoxingrNaNa
```

你可以自由使用、复制、修改、合并、发布、再分发、再授权，甚至商业销售，只需在所有副本或实质性部分中保留上述版权声明与本许可声明。本软件按“原样”提供，不附带任何明示或默示担保，包括但不限于适销性与特定用途适用性；作者不对任何索赔、损害或其他责任负责。

### 第三方组件

| 组件 | 许可 | 需要履行的义务 |
|---|---|---|
| [Shizuku API](https://github.com/RikkaApps/Shizuku-API) | Apache-2.0 | 保留其版权与许可声明；不得使用其作者或项目名义为本项目背书 |
| AudioPlaybackCapture / MediaProjection | Android 系统接口 | 无 |

本项目不含 GPL / AGPL 代码，因此不承担整体开源传染义务；如需引入此类组件，请先评估许可证兼容性。

### 免责声明

音频采集与录制仅用于可视化欣赏与个人创作。请遵守当地法律法规与平台规则，不要用于录制或传播你无权录音、录屏的内容（例如受版权保护的音乐、受保密约束的通话与会议）。因使用本项目造成的任何直接或间接损失，包括录制失败、文件损坏、设备发热或异常，作者不承担任何责任。

### 隐私

应用不申请网络权限，不上传任何数据，不含广告与统计 SDK。音频分析与画面渲染全部在设备本地完成；导出文件写入相册目录 `Movies/AuroraViz`。
