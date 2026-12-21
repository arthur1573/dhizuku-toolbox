# 第三方组件声明

本仓库 `app/assets/` 下的四个 APK、以及打包进 `DhizukuToolbox-*.apk` 的同一批文件，均为**上游原版、未做任何修改**的直接再分发。版权归各自作者，本仓库不声明任何权利。

本仓库自有代码（`app/src`、`build.sh`、文档）以 MIT 发布，见 [LICENSE](../LICENSE)。

| 组件 | 版本 | 上游 | 许可证 | 许可证全文 |
|---|---|---|---|---|
| Shizuku | 13.6.0 | https://github.com/RikkaApps/Shizuku | Apache-2.0 | [Shizuku-Apache-2.0.txt](licenses/Shizuku-Apache-2.0.txt) |
| Dhizuku | 2.13.1 | https://github.com/iamr0s/Dhizuku | GPL-3.0 | [GPL-3.0.txt](licenses/GPL-3.0.txt) |
| TelemetryCleaner | 1.7 | https://github.com/Eynnzerr/TelemetryCleaner | MIT | [TelemetryCleaner-MIT.txt](licenses/TelemetryCleaner-MIT.txt) |
| X Labs 幻实验室 | 5.0 | 无公开仓库；作者 ItosEO，官方下载 https://down.itostar.com.cn/itos%E5%BC%80%E5%8F%91%E7%9A%84app/%E5%B9%BB%C2%B7%E5%AE%9E%E9%AA%8C%E5%AE%A4 | 未公开声明 | — |

## 各许可证对本仓库的要求

**Apache-2.0（Shizuku）**：允许再分发，需保留许可证与版权声明、注明修改。本仓库未修改该 APK，仅在本文档中给出上游地址与该许可证全文。

**GPL-3.0（Dhizuku）**：允许再分发二进制，条件是随附完整许可证文本、保留版权声明，并能获取对应源码。本仓库随附 [GPL-3.0.txt](licenses/GPL-3.0.txt)，对应源码在上游仓库 https://github.com/iamr0s/Dhizuku 公开可取。

**MIT（TelemetryCleaner）**：允许再分发，需保留版权声明与许可证全文，见 [TelemetryCleaner-MIT.txt](licenses/TelemetryCleaner-MIT.txt)。

**X Labs 幻实验室**：作者未公开源码与许可证。本仓库保存该 APK 仅为让工具箱开箱可用，版权归原作者所有；若作者提出异议会立即移除，并改为在文档中只给官方获取方式。

## 如果你要再分发本工具箱

- 本仓库自有代码是 MIT，可以自由使用。
- 但你同时再分发了上面三个（可能是四个）第三方 APK，需要一并保留 `docs/licenses/` 下的许可证文本与本文档，并保留上游地址。
- Dhizuku 的 GPL-3.0 要求你同样能获取其源码，最简单的方式是保留指向上游仓库的链接。