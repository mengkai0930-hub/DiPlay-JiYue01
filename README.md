# DiPlay · 极越 01 社区适配

基于 [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) `v0.2.23` 的独立社区分支。包名 `com.shihab.diplay.jiyue`，与上游 BYD 包并存，不覆盖原版。

## 当前版本

- **`0.2.23-jiyue01.4`**（versionCode `23004`）
- 接入小宇宙作者提供的 **Simo Companion SDK 1.2.1**：非媒体 Adapter-only，`PROTOCOL=1`、`CAPABILITIES=0`；不声明 Playback、歌词、音频焦点、外观或全屏能力，不干扰 CarPlay 音频。
- DiPlay 目标屏幕改为从左到右的 **第 2、3 屏**（全局 `x=2160..6480`，4320×960），不占主驾第 1 屏。启动时请求 Android freeform bounds，并在宿主 Window 请求同样尺寸作为 OEM 补救。
- 若系统仍只给第 3 屏 2160 宽单窗，DiPlay 回退为单屏可用；若给完整 6480 宽画布，则取右对齐的 4320 宽区域。
- 保留原车上下栏；顶部80 px/底部120 px避让会扣除系统已消费insets。逻辑 CarPlay canvas 为4320×760，物理尺寸按单屏300 mm换算两屏约600×106 mm。
- Release 预置更新通道 `mengkai0930-hub/DiPlay-JiYue01`，设置→关于→检查更新可手动下载覆盖安装。

## 下载与安装

- [最新 Release](https://github.com/mengkai0930-hub/DiPlay-JiYue01/releases/latest)
- [直接下载 0.2.23-jiyue01.4 APK](https://github.com/mengkai0930-hub/DiPlay-JiYue01/releases/download/v0.2.23-jiyue01.4/DiPlay-JiYue01-0.2.23-jiyue01.4.apk)
- APK 大小：20,009,574 字节
- SHA-256：`35c31a18a319d453bc36930389fcfcea1afe3a0c975d86b0c033c9d81bdd1d5f`
- 适用：极越 01 / 64 位座舱 / `arm64-v8a`；Android 7.0+（API 24+），目标 Android 17（API 37）。
- 签名证书 SHA-256：`50433bfd18c4450e6ba667deda428539d4f2a3b088fa4e68072f3db0e05687b5`（与 `.1`–`.3` 同签名，可直接覆盖旧适配版）。

## 小宇宙协作者与实车边界

Manifest 导出 `SimoCompanionDiscoverService` 供小宇宙 48.1.22 扫描；可在其协作者目录中手动打开。由于不声明外观最小集 `ADAPT_CHROME|ADAPT_THEME`，Host 不会把 DiPlay 作为语音/滚轮自动拉起的受管应用。

SDK 的全屏控制器只管理应用自己的系统栏，不能把窗口移到2、3屏；两屏位置由本分支 `Jiyue01Profile` 自己请求。**没有极越01实车与 iPhone 联调，以下仍待真机确认**：OEM 是否接受客户端4320×960@x2160 bounds；4320×760超宽CarPlay是否被当前iOS与8295解码器完整支持；小宇宙目录显示与触控音频稳定性。该分支是社区实验构建，不是 Apple、极越、吉利、百度或小宇宙官方产品。

## 后续更新

安装 `.4` 后在车机 DiPlay → 设置 → 关于 → 检查更新；发现新版后手动点下载，SHA-256校验后由Android系统安装器确认覆盖安装。后台只检查版本信息，不会自动下载或安装。发布新版本须保持同包名、同签名并使用递增的versionCode。

## 源码与许可

本仓库 `main` 保存修改后的源码快照（私有签名密钥、运行认证资产与构建产物不入库）；每个 Release 另附对应源码 ZIP，其中包含 `docs/SIMO_COMPANION.md`、`docs/JIYUE_UPDATES`相关说明及所导入的 Simo Companion SDK AAR。上游 DiPlay 为 GPL-3.0；界面部分沿用 DiAuto（AGPL-3.0）；Simo Companion SDK 归其原作者所有。原上游许可与第三方声明见源码包内 LICENSE、docs/THIRD_PARTY_NOTICES.md 与 docs/licenses/。
