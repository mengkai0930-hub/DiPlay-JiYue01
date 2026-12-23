# DiPlay 极越 01 社区适配分支

基于上游 [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) `v0.2.23`（2026-12-22）源码的独立构建，包名 `com.shihab.diplay.jiyue`，当前版本 `0.2.23-jiyue01.4`。更新通道为本仓库 `mengkai0930-hub/DiPlay-JiYue01`。它不覆盖官方 BYD 包，也不依赖官方更新通道升级自己。

> 这是社区实验构建，不是极越或苹果官方产品。代码、单测、APK 结构与签名在本工作区验证；**没有极越 01 实车，因此实车画面、iPhone 连接、麦克风/通话与方控尚未验收**。上游本身也明确只重点支持 BYD 车机。

## 为什么不能直接把上游装上车

极越 01 的座舱是 64 位高通 8295 平台，一体式 35.6 英寸 6K 屏硬件总分辨率为 6480×960；车机把界面分给主驾、中控、副驾，第三方应用常见可见窗口为中间的 2160×960，实际内容宽度又可能读到 2032×960 或约 2183×960。不同来源的口径记在《越狱小白鼠群知识库》（截点 2026-12-22 11:39），它是群聊整理而不是原厂规格书，因此代码没有把某一个“中间宽度”硬编码成唯一事实。

上游 0.2.23 的默认路径是：

1. `hide_top_bar`、`hide_bottom_bar` 默认 `true`，进入 CarPlay 就隐藏系统栏；在极越上容易让 DiPlay 从中间单窗扩到整块长屏，盖住主驾 SR 或原车界面。
2. CarPlay 画布直接取整个 Android 窗口。若窗口是 6480×960，就把 6.75:1 的超宽画布交给 iPhone；即使 iPhone 只在中间画出可用界面，窗口其余部分仍由 DiPlay 的黑色根布局占据。
3. 原车顶部状态区和底部 Dock 并不是普通的 BYD DiLink 布局。群友在 0.2.7–0.2.22 各版本报告过上下遮挡、安全区花屏、框外强制红黑、强制全屏等不同现象；A-Ronshen 的“强制极越全屏”演示实际是银河 E8，不能算极越 01 实车验收。

## 本分支改了什么

### 1. 自动识别极越，保留用户决定权

新增 `common/src/main/java/com/shilapi/xcertplay/Jiyue01Profile.kt`：

- 依据 `Build` 标识中的 `jidu` / `jiyue`、已安装的极越系统包 `com.jidu.capservice`、`com.jidu.map`、`com.jiduauto.app`，或约 6.75:1 的 6K 一体屏形状自动识别。
- 公共 Manifest 的 `<queries>` 增加这三个包，Android 11+ 才能查询到它们。
- 首次使用跟随自动识别；用户在设置里手动关掉后不会被再次强行打开。
- 该模式位于“设置 → 高级 → 显示（实验性）”，有实验性后缀与 14 种语言文案。

### 2. 不再默认隐藏原车上下栏

`AirPlayPersistence.loadHideTopBar/loadHideBottomBar` 在未保存用户偏好时，对极越模式返回 `false`。用户明确保存过“隐藏”时仍尊重该偏好。在设置中打开极越模式会同步关闭隐藏上下栏和 Harman 全屏位；宿主 `applyFullscreenMode()` 在极越模式下也不会走 Harman 分支。

### 3. 只使用从左到右的第 2、3 屏

`CarPlayHostActivity` 保留真实宿主窗口尺寸用于布局比较，但启动会话时：

- 将 6480×960 一体屏按物理顺序记作 1、2、3 屏，每屏名义宽 2160 px；DiPlay 目标区域是第 2、3 屏，即全局 `x=2160..6480`、宽 4320 px，不占第 1 屏；
- 启动 CarPlay 任务时用 Android 公开的 `ActivityOptions.setLaunchBounds(Rect(2160,0,6480,960))` 请求右侧两屏；宿主 Activity 创建时也会把自身 Window 的请求宽高/位置设为 `4320×960 @ (2160,0)`，给忽略启动参数的 OEM 启动器一次补救；
- 若系统给出完整 6480×960 画布，`Jiyue01Profile.pane()` 取右对齐的 4320 px；若任务已经按请求位于2、3屏，本地窗口宽就是4320，填满自身；若系统仍把任务限制在第3屏单窗2160，则回退为2160宽，至少不越界；
- 纵向为原车顶部 80 px、底部 120 px 留位，但会扣除 Android 已经通过系统栏 inset 从窗口高度里拿走的部分，避免二次内缩。例如测得 view 为 2160×880、top inset 已是 80 px，只再让出底部 120 px，得到 2160×760；若 view 已是 2160×760 且 top/bottom inset 为 80/120，则原样使用。若宿主视图尚未附带 inset（或纯几何调用），回退规则是全高（≥ 900 px）让出上下 200 px，较矮窗口不再重复扣；
- 宽高都取偶数以适配硬件解码器；
- 极越模式下跳过分屏、侧栏、旋转方形画布，避免把“主驾/中控/副驾”误当成 Android 多窗口。

例如 6480×960 全屏窗口 → 逻辑画布 4320×760，位于 `(2160, 80)`；请求到的 4320×960 任务 → 4320×760，本地位于 `(0, 80)`；旧系统若只给2160×960 → 2160×760。

### 4. 画面、遮罩、触控使用同一矩形

`contentRect()` 在极越会话中把协商后的 CarPlay 画布等比放进上述面板。TextureView 的画面变换、SurfaceView 回退布局、黑角遮罩和 `onHostTouch()` 的触点归一化都继续读取这同一个 `CarPlayVideoLayout`，没有另改触控协议。画布被缩放时仍按同一比例适配，不会拉伸。

### 5. 物理尺寸按一屏基准换算两屏

上游用“当前像素 / 检测到的最大像素 × 物理宽度”估算给 iPhone 的物理尺寸，会在极越长屏上误报。本分支把用户配置宽度作为**单屏2160 px的逻辑物理宽度**（上游默认300 mm）：2160宽单屏报300×106 mm，4320宽两屏报约600×106 mm，使两屏时的 CarPlay 控件仍保持单屏时的物理大小，而不是缩小一半。用户原有的 CarPlay 大小设置仍能用。

### 6. 独立包名、版本与 ABI

- `applicationId = com.shihab.diplay.jiyue`，可与 `com.shihab.diplay` 共存；
- 版本演进：`23001 / .1` 首次显示适配；`23002 / .2` 加入手动更新器；`23003 / .3` 固定到本仓库更新通道并发布；`23004 / .4` 接入 Simo Companion SDK 1.2.1 并把 DiPlay 限定到第2、3屏。后续发布必须继续递增 `versionCode` 并使用同一签名密钥；
- `shared/build.gradle` 只打包 `arm64-v8a`，对应极越 01 的 8295 64 位座舱；不发布 x86 模拟器库。

### 7. 分支自己的手动更新器

- 上游原本已有“设置 → 关于 → 检查更新 / 下载更新 / 安装”的流程，但更新源写死在 `shihabal3amri/DiPlay`，直接沿用会把 BYD 上游包当成极越分支的更新。
- 本分支新增 `UpdateChannel`，从构建参数 `-PupdateRepo=owner/repo`（或环境变量 `DIPLAY_UPDATE_REPO`）把本分支公开 GitHub 仓库编译进 `BuildConfig.UPDATE_REPO`。App 只访问该仓库的 Releases API；未配置时明确提示“尚未绑定更新通道”，**绝不会回退到上游 BYD 发布源**。
- 仍沿用上游已测试的安全链路：GitHub Releases 元数据 → 手动点“下载更新” → 下载 APK 与 `SHA256SUMS.txt` → 校验 SHA-256 → 交给 Android 系统安装器覆盖安装。车机上仍需允许 DiPlay 安装未知来源应用；Android 还会强制校验证书与包名，签名不同的包无法覆盖。
- `UpdateVersion` 支持分支修订号：`0.2.23-jiyue01.2 < -jiyue01.3 < -jiyue01.10`，更高的上游数字核心（如 `0.2.24-jiyue01.1`）也高于旧的 `0.2.23-jiyue01.*`；最终版高于同一数字核心的预发布版。这样以后不必为了触发更新而伪造上游版本号。
- `UpdateAvailability` 会记录缓存更新来自哪个仓库；切换通道后旧通道缓存的安装包不再被提供。
- 后台检查仍是可关闭的元数据检查，不会自动下载或自动安装；真正的更新由车机上的“检查更新 / 下载更新 / 安装”按钮触发。
- 旧 `.1/.2` 没有固定本仓库的通道，`.3` 已把 `mengkai0930-hub/DiPlay-JiYue01` 编译为默认更新源；`.4` 继续沿用该源，安装后在“设置 → 关于 → 检查更新”即可获取后续版本。

### 8. 小宇宙 Companion SDK 1.2.1 适配

- 使用小宇宙作者随群提供的 `simo-companion-sdk-1.2.1(3).zip` 内的官方 AAR（SHA-256 `8b0f181077ab11ebfea1e2afd8c16e2b54f2778bdd59499d31422109e1a12311`），文件位于 `common/libs/simo-companion-sdk-1.2.1.aar`；未复制 AIDL、未混入 JAR，也未打包任何 Host 私有类。
- `SimoCompanionBridge` 以非媒体 Adapter 身份接入小宇宙：每个 App 进程一条 `HandlerThread` + 一个 `AdapterClient`，使用 `Wire.CompanionProtocol.HOST_PACKAGE`，注册协议 major 1。`SimoCompanionDiscoverService` 按 SDK 要求导出 `kmp.buquee.simo.companion.adapter.DISCOVER`，`PROTOCOL=1`、`CAPABILITIES=0`。
- **明确不声明** Playback、歌词、音频焦点、CHROME/THEME/BACKGROUND/OPACITY、诊断日志、生命周期或全屏请求能力位。因此小宇宙不会把 DiPlay 当作受管播放器，也不会用 Host 的留边策略改变 CarPlay 投影画面或音频路由；DiPlay 只出现在已发现的协作者目录中。按 SDK 文档，用户可以从协作者中心手动打开它；能力位为0时不满足自动语音/滚轮放行最小集，这是有意的诚实声明而非遗漏。
- 小宇宙 SDK 的 `FullscreenController` 只管理系统栏，明确不改变窗口区域，不能用来把 App 改到2、3屏。因此两屏位置由本分支自己的 `Jiyue01Profile` 启动 bounds / Window params 实现，未把 SDK 当作窗口布局控制器，也未修改小宇宙宿主 APK。
- 依据 SDK `acceptance.md`：编译、单测、清单发现和 Robolectric 检查不等于实车验收；极越的 OEM freeform 是否接受客户端 bounds 请求、小宇宙 48.1.22 是否在目录中显示 DiPlay，需在车上验证。

## 构建与运行资产

- 工具链：JDK 25、Android SDK Platform 37.0、Build-Tools 36.0.0、NDK 28.2.13676358、仓库自带 Gradle Wrapper 9.5.0。
- 源码本身不含 CarPlay/Android 签名密钥。要产出可独立向 iPhone 发起隔空播放的 APK，需按上游 `docs/BUILD.md` 通过外部 `DIPLAY_AUTH_ASSETS_DIR` 提供 `offline-mfi/identity.pk8` 与 `offline-mfi/certificate.p7b`，或使用 USB/CH341 认证适配器。
- 本工作区的交付 APK 使用从上游公开发布的 `DiPlay-0.2.23.apk` 提取的同一组实验性测试身份资产，并用本分支自建密钥签名。这些资产不在源码目录或源码包中；APK 里仍可被提取，不能视为 Apple 认证或新的私有凭证。
- 发布构建环境变量：`DIPLAY_AUTH_ASSETS_DIR`、`ANDROID_KEYSTORE_PATH`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`；另用 `-PupdateRepo=owner/repo` 绑定本分支的公开 GitHub 更新仓库，`-PjiyueVersionName` 与 `-PjiyueVersionCode` 指定递增后的版本，然后运行 `gradlew :mobile:assembleRelease`。仓库外的 `release-tools/publish-update.cmd` 会自动完成这些步骤并上传 Release。

## 使用

1. 确认车机为极越 01、64 位环境且允许安装第三方 APK；本包只适用于 arm64-v8a。
2. 在隔离目录保留原版 DiPlay 与个人配置备份，再安装本分支 APK。它不会覆盖原版，也不需要卸载原版。
3. 首次打开后进入“设置 → 高级 → 实验性显示”，确认“极越 01 / 6K 2、3 屏模式（实验性）”已按识别结果启用。若误判可手动关闭。车机若已装小宇宙 48.1.22，可在其协作者列表查看 DiPlay；实际窗口是否覆盖2、3屏以实车桌面为准。
4. 更新时进入“设置 → 关于”，点“检查更新”；发现新版本后点“下载更新”，校验通过后点“安装 …”，在系统安装界面确认覆盖安装。首次需允许该应用安装未知来源包。
5. 通过“设置 → 诊断 → 保存诊断报告”或 `adb logcat -s xcertplay-usb` 保存结果。日志应出现 `Jiyue 01 profile: host=... pane=...` 以及 `CarPlay size=... canvas=2160x760`（单窗或全宽窗口的 host 值会不同）。
6. 若画面仍遮挡或位置不对，先关闭该实验模式做 A/B 对照，并记录实际窗口 `wm size`、`dumpsys display` 和诊断报告，再调整几何参数；不要靠盲改系统分区或桌面。

## 自动验证与边界

- 新增 `Jiyue01ProfileTest`：6K 形状识别、全宽/单窗/已内缩/竖屏几何、物理尺寸、极越服务包自动识别、用户覆盖和原车栏默认值。
- 新增 `CarPlayHostJiyue01Test`：协商画布 2160×760 与 300×106 mm、不声明分屏/侧栏区域、画面与触点的共用矩形、极越模式不落 Harman 全屏位。
- 仓库原有设置翻译、实验标题后缀、设置布局政策等测试应继续通过；完整结果见交付的验证报告。
- 本分支只适配显示与窗口。极越的车辆数据、方控、空调、氛围灯、仪表副屏没有接入；上游的 Geely/Lynk 方控与仪表代码明确只对 `geely_fx11 / CS11_A4` 放行，不会自动把极越当吉利星越 L。
- 有线/无线连接、音频、电话、Siri、麦克风稳定性直接继承上游 0.2.23，在极越上的表现需实车测试；知识库中群友对 DiPlay 的断连、耗电、遮挡、安全区花屏等报告仍应视为未解决风险。
- 驾驶中不要做安装、重启、排障或查看诊断；先在驻车状态验证。任何适配都不能替代对原车仪表、SR、摄像头和驾驶安全的确认。

## 许可与来源

上游为 GPL-3.0；界面与网站部分沿用 DiAuto（AGPL-3.0），原有 `LICENSE`、`docs/THIRD_PARTY_NOTICES.md` 与 `docs/licenses/` 均保留。CarPlay 与 Apple 是其各自权利人的商标；本项目与 Apple、极越、吉利、百度均无隶属或背书关系。
