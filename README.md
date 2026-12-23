# DiPlay · 极越 01 社区适配

基于 [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) `v0.2.23` 的独立社区分支。包名 `com.shihab.diplay.jiyue`，与上游 BYD 包并存，不覆盖原版。

## 当前版本

- **`0.2.23-jiyue01.3`**（versionCode `23003`）
- 6K 中屏显示适配：保留原车上下栏，在 6480×960 全宽画布上只协商居中 2160 px 面板。
- 车机端手动更新：设置 → 关于 → **检查更新 → 下载更新 → 安装**。
- 更新通道已预置为本仓库 `mengkai0930-hub/DiPlay-JiYue01`；不会访问上游 BYD 发布源。
- Release 同时上传 APK、`SHA256SUMS.txt` 与完整源码归档。

## 下载与安装

- [最新 Release](https://github.com/mengkai0930-hub/DiPlay-JiYue01/releases/latest)
- [直接下载 0.2.23-jiyue01.3 APK](https://github.com/mengkai0930-hub/DiPlay-JiYue01/releases/download/v0.2.23-jiyue01.3/DiPlay-JiYue01-0.2.23-jiyue01.3.apk)
- APK 大小：19,959,570 字节
- SHA-256：`a3222d85a8c3ebbc612fe0dec538daf1e198515da6b572d0ce6f0baa5e91f04b`
- 适用：极越 01 / 64 位座舱 / `arm64-v8a`；Android 7.0+（API 24+），目标 Android 17（API 37）。
- 签名证书 SHA-256：`50433bfd18c4450e6ba667deda428539d4f2a3b088fa4e68072f3db0e05687b5`（与 `.1`、`.2` 同签名，可直接覆盖旧适配版）。

安装前核对 SHA-256。该分支是社区实验构建，不是 Apple、极越、吉利或百度官方产品；目前没有极越 01 实车与 iPhone 的完整验收结论。

## 后续更新

安装 `.3` 后，在车机 DiPlay → 设置 → 关于 → 检查更新。发现更新后点下载，校验 SHA-256 后由 Android 系统安装器确认覆盖安装；后台只检查版本信息，不会自动下载或安装。

以后发布由维护者的发布脚本构建同签名 APK 并上传新 Release；不要更改包名或签名密钥，否则 Android 会拒绝覆盖安装。

## 源码与许可

本仓库 `main` 保存修改后的源码快照（私有签名密钥、运行认证资产与构建产物不入库）；每个 Release 另附对应源码 ZIP。上游 DiPlay 为 GPL-3.0；界面部分沿用 DiAuto（AGPL-3.0）。原上游许可与第三方声明见源码包内 LICENSE、docs/THIRD_PARTY_NOTICES.md 与 docs/licenses/。
