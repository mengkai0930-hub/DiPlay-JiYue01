# 小宇宙 Companion SDK 1.2.1 与极越 2、3 屏适配

## 输入的适配包

适配包来自小宇宙作者随群提供的 `simo-companion-sdk-1.2.1(3).zip`（352,006 字节），不是播客 App，也不是可安装的桌面 APK。包内提供：

- `simo-companion-sdk-1.2.1.aar`（SHA-256 `8b0f181077ab11ebfea1e2afd8c16e2b54f2778bdd59499d31422109e1a12311`），随包 `SHA256SUMS` 校验一致；
- Adapter / Playback / Extensions 协议文档、Java SDK 与示例；
- 作者提供的 `acceptance.md`、`AI_INTEGRATION.md` 与源码接入指南。

本工程只导入 AAR 到 `common/libs`，由 `common/build.gradle.kts` 引用一次。未加入随包 JAR，不复制 AIDL 或生成常量，也不包含小宇宙 Host 私有实现。

## 接入范围：非媒体 Adapter only

`SimoCompanionBridge` / `SimoCompanionDiscoverService`：

1. Manifest 导出 `SimoCompanionDiscoverService`，带 `kmp.buquee.simo.companion.adapter.DISCOVER`、`PROTOCOL=1`、`CAPABILITIES=0`；公共 Manifest 已声明 `com.jidu.media.universe` 包可见性。
2. 进程启动后（仅极越模式），创建一条 `HandlerThread("diplay-simo-companion")` 和一个 `AdapterClient`。Binder、缓存读取与连接均在 worker 线程。
3. `AdapterClient.Listener` 完整实现：`policy`/`diagnostics` 因未声明相关能力而不改 UI；若收到未声明的 `lifecycle`，在 worker 回执 `DENIED + unsupported_command`；持久化失败仅记录本地警告，不虚报成功。
4. 不声明 Playback，因此不连接 `PlaybackClient`，不注册第二套媒体会话或音频焦点，不上报或控制 CarPlay 音频/歌词。
5. 能力位为 `0`：不声称支持 `ADAPT_CHROME`、`ADAPT_THEME`、`ADAPT_BACKGROUND`、`ADAPT_WINDOW_OPACITY`、`SUPPORTS_DIAGNOSTICS`、`SUPPORTS_LIFECYCLE` 或 `ADAPT_FULLSCREEN`。按 SDK 的入口规则，这意味着 DiPlay 可被发现/展示，但不满足 Host 自动语音/滚轮代起的 `CHROME|THEME` 最小集；用户仍可从协作者中心手动打开。

SDK 明确说明 FullscreenController 只管理应用当前 Window 的系统栏，不改变窗口所属区域，也不让 Host 操作第三方窗口。因此屏幕范围由下面的本分支逻辑处理，不借助 SDK 越权。

## 极越三屏编号与 DiPlay 的两屏目标

一体屏总宽 6480、高 960，按从左到右三个名义列（2160 px/列）编号：

| 屏 | 全局 x 范围 | DiPlay |
|---|---|---:|
| 1（主驾） | 0..2160 | 不占用、不改写其显示 |
| 2（中控） | 2160..4320 | 目标区域左半 |
| 3（副驾） | 4320..6480 | 目标区域右半 |

目标 bounds：`Rect(2160, 0, 6480, 960)`，宽4320、高960。

### 窗口归属

- `OwnScreenStart.start()` 启动 DiPlay 自己的 CarPlay Host 时，若极越模式启用，用 API 24+ 的 `ActivityOptions.makeBasic().setLaunchBounds(targetBounds())` 附带标准启动边界。Activity 上下文与 Application 上下文重试路径都保留 options；若 OEM 拒绝，沿用原来的日志与失败安全处理。
- `DiPlayActivity` 与 `CarPlayHostActivity` 在自身 `onCreate` 还请求 `LayoutParams(width=4320,height=960,x=2160,y=0,gravity=TOP|START)`。这是对忽略 launch bounds 或复用旧任务的 OEM 的补充；标准 Android 若不支持客户端改 Activity task bounds，会维持其自身 frame，不假定请求成功。
- 真机若仍把任务锁在单屏2160，应用不会崩溃或越界：渲染器按实际窗口宽回退。最终是否被极越 WindowManager 采纳，需实车确认。

### CarPlay 逻辑画布与渲染

- `pane(windowWidth,windowHeight)` 取右对齐、最多4320宽的偶数区域：6480全宽→`(2160,80,4320,760)`；4320两屏任务→`(0,80,4320,760)`；2160单屏→`(0,80,2160,760)`。
- 顶部80 px、底部120 px留位仍扣除 Android 已消费的 system-bar insets，防止二次内缩。
- 逻辑 AirPlay canvas 为4320×760（无insets时）；物理宽度按单屏2160≈配置300 mm换算为两屏≈600 mm，高度约106 mm，避免 CarPlay 控件因两倍像素而缩半。
- TextureView/SurfaceView变换、黑角遮罩和触点映射仍共用 `contentRect()` 的同一个 `CarPlayVideoLayout`。

## 验收状态

已验证（JVM/Robolectric，不代表车机结果）：

- Manifest 可发现 Adapter，协议1、能力0；Playback DISCOVER 不存在。
- 6480×960→4320×760 at (2160,80)；4320×960→4320×760 at (0,80)；单窗2160回退正确。
- 物理尺寸2160→300×106 mm、4320→600×106 mm。
- Host Activity 请求窗口属性4320×960 @ (2160,0)，`OwnScreenStart` 的 options 构建路径编译并由单元测试覆盖核心几何。
- 更新器、显示、翻译与设置政策回归待本轮完整结果补充。

未验证：

- 没有极越01实车：OEM freeform 是否接受客户端bounds、是否显示在2+3屏且不触发主驾SR变化未实测。
- 没有连接 iPhone：4320×760 的超宽 CarPlay 协商在实车8295解码器/当前iOS上的画面、触控、音频未实测；若iPhone拒绝该画幅，需根据真实诊断另调canvas或分区方案。
- 没有小宇宙48.1.22运行环境：协作者目录是否显示、手动打开及断开重连未实测；未修改宿主APK，也不保证它提供DiPlay的专用入口。
