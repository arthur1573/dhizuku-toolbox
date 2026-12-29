# Dhizuku 工具箱 交付说明

## 未发布（本地改动 89）

- 组件包改走 Cloudflare 中转：新增 `/components-dl/<owner>/<repo>/<tag>/<file>.apk`（Pages Function），由边缘拉取上游 release 再流式回给手机，首次拉回按 URL 缓存 24 小时；只放行三个白名单仓库、只收 `.apk`、拒绝 `..`。此前 App 直连 `github.com/releases/download`，国内容易慢或断。
- 清单里同时给出 `upstream`（GitHub 原始地址）：中转不通时 App 自动改直连再试一次，提示栏会写明「站点中转不通（原因），改直连 GitHub 下载…」。两条都失败才报错。
- 组件下载显示进度：提示栏写「正在下载 Dhizuku 42%（1.3 MB / 3.0 MB）」，组件行同步显示百分比，「安装全部」按钮按 10% 一档换字；服务端不给 Content-Length 时退化成只显示已下载体积。

- 站点 `/components-update.json` 改成抓 release 页（`/releases/latest` 的 302 给 tag，`/releases/expanded_assets/<tag>` 给资产列表），不再调 `api.github.com`。未认证 API 是每 IP 60 次/小时，Workers 共享出口常被整段打满，87 上线当晚线上就只返回空清单 `{}`。
- 点组件行但确实没有能装的东西时给出提示：上游有新版而清单没拿到，就直说「先点检查更新再试」；已经最新就说明不用再装。此前这种情况点上去什么都不发生。
- CI 的 `paths-ignore` 细化：改 `docs/site/**`（站点与 Pages Functions）会正常触发构建和部署。此前整段 `docs/**` 被忽略，站点代码改了根本不会上线。
- 内置 Dhizuku 仍是 2.13.1（versionCode 21，minSdk 23）。上游已到 2.14.0，能不能升由下面的在线更新决定，内置包不倒着升。
- 组件行不再把上游 tag 当成装得到的目标：能装只来自两处——内置包，或已经拿到下载清单的上游包。内置包比已装高时显示「可升级到 <内置版本>」，只有上游有新版且下载清单到手时显示「可升级到 <上游版本>」，否则显示「已安装 x · 上游 y」。「可升级到 2.14.0」却点安装没反应，就是这条引起的。
- 「安装全部」没东西可装时的提示改为「内置的组件都已装上且是最新」，不再与上游版本号并存时自相矛盾。
- 组件在线更新：点「检查更新」会顺带拉 `/components-update.json`（新加的 Pages Function，抓上游 release 页取正式 APK 直链，跳过 testkey 变体，缓存 30 分钟）。上游比内置包新时，点组件行即下载并用安装会话安装；下载包按包名 + 记录过的签名证书 + versionCode 递增 + minSdk 四项自检，任何一项不过就丢弃并回落内置包。下载失败时提示原因，内置包能升会自动改走内置包。
- 去掉「删除非机主用户」「卸载账号所属应用」两个按钮：它们只在日志里写字（日志已改为落盘），界面点了没反应；清障改由清单指向 3.1–3.3 的手动步骤。

## 已发布（vc 85–86，此前未记）

- 预检改为常驻清单：Shizuku / 其他用户 / 系统账号 / 设备所有者四项用 ✓ ✕ 逐项点亮，进页面自动复查，阻塞项对应的清理按钮随之出现，不再只在日志里刷文字。
- 版本号自检抽成 `scripts/check-version.sh`，本地 `build.sh` 与 CI 共用：version.txt 纯数字、versionName 与分支名一致、必须大于已发布号、包内注入值复核。

## 未发布（本地改动 82）

- 发布产物文件名改回固定（`DhizukuToolbox-v4.0.apk`，R2 为 `dhizuku-toolbox-4.0.apk`）：第三方索引（如 Shizuku Apps Directory）抓到的下载链接不会再指向已删除的旧包，Release 每次发版覆盖同名资产；代价是 Release 下载计数每次归零。换掉原先带 versionCode 的命名，那条 2026-12-23 的决定作废。
- latest.json 的 `url` 带 `?v=<versionCode>`，避免固定文件名被 CDN 当成旧资源返回。
- 发版时顺手清理 R2 里按 versionCode 命名的历史对象。
- 新增 `shizu_store.json` 与 `fastlane/metadata/android/en-US/images/icon.png`，供 Shizuku 类索引读取包名、分类与真实图标。

## 未发布（本地改动 48–69）

- 日志区与「复制日志」按钮移到页面最下方（使用说明之后），中间用分隔线隔开。
- Dhizuku 状态行（未激活黄字 / 已激活绿字）从「② Shizuku 设置」末尾移到「④ 用 Shizuku 激活 Dhizuku」按钮下方；使用说明第 5 步与 README 措辞同步。
- 页面最下方新增 Shell 区块：输入框 + 「执行」，经 Shizuku 以 shell 身份跑任意命令，输出显示在输入框下方并同步写入日志。用于排查设置里看不到的账号（`dumpsys account`）、用户（`pm list users`）。
- Shell 区块内置 6 条常备命令（`dumpsys account`、`pm list users`、账号类型提取、`dpm list-owners`、`dumpsys device_policy`、`dpm set-device-owner`），点一下即复制到剪贴板并填入输入框。
- 日志独立成页：主界面的日志框与「复制日志」按钮改为「查看日志」，点开进入 LogActivity（尾部 100 KB、可选中、复制日志在页内）；`log()` 改为只落盘，Shell 执行结果只显示在 Shell 区块下方。
- 版本状态行从「检查更新」上方移到按钮下方，并按结果着色：已是最新／已更新为绿，检查、下载、安装、权限失败为红，进行中为灰。
- 去掉 ②③④⑤ 四个区块标题下的说明小字（②那行仍作状态行使用，有内容时才显示）。
- 应用内更新：体积与 SHA-256 校验移进线路循环，哈希不符视为该线路失败并换下一条（镜像 → GitHub Release），不再直接报错退出；这类失败报错不再显示内部异常类名。
- Shell：输出统一写进输入框下方的结果框（未运行/未授权/空命令提示也在那里），每次输出后页面自动滚到底；超过 20 万字符只留尾部。
- 「取消激活」去掉整块说明弹窗：直接打开 Dhizuku，并用底部 Toast 提示「点右上角菜单 →「取消激活」」；未装 Dhizuku 时 Toast 指回 ① 安装组件。
- 组件版本检查加固：`/components.json` 改为跟随重定向取 tag、每个仓 5 秒超时并重试一次，缺的用同站快照 `components-fallback.json` 补齐（发版时生成），完整结果缓存 30 分钟；App 端区分「部分查到」，未查到的组件回落灰色「已安装 x」，全部失败时也重置三行，不再残留上一次的绿色结论。
- 发布产物改名带 versionCode（`DhizukuToolbox-v4.0-vcNN.apk`，R2 为 `dhizuku-toolbox-4.0-vcNN.apk`）：GitHub Release 不再覆盖同名资产，下载计数能累积、旧包可回退；App 端下载先试带 vc 的 R2 对象，再回退到旧名。
- 日志页新增「保存日志」：走系统另存为，文件名带时间，存的是整份日志（界面只显示尾部 100 KB）。
- 组件行窄屏排版：描述行单行省略、状态最多两行右对齐，版本号只显示主版本（13.6.0.r1086… → 13.6.0）。
- 打开「安装未知应用」设置页回来后自动续装：安装全部与单个组件都记住来意，权限给上就接着装，不用再点一次。
- 组件版本检查改为手动：启动不再联网，点「检查更新」时一并联查三个组件，结果显示在各自组件行右侧 —— 最新显示「已是最新版 x.y.z」，有更新显示「已安装 x · 可升级到 y」（橙色）；失败改为 Toast。
- 组件版本检查改为读站点上的 `components.json`（Pages Function 实时抓上游 release，边缘缓存一小时），App 端不再直连 GitHub，也不需要定时任务。
- 更新检查与下载只走 Pages、R2 两条线路，去掉 GitHub API / Release 兜底；两条都不通直接报「检查失败：Pages 和 R2 都连不上，稍后重试。」

## 未发布（本地改动 47）

- 回退区改名为「⑤ 完成」，按钮改「取消激活」：点它弹窗说明「设备所有者只能在 Dhizuku 里取消」，点「去 Dhizuku」才跳转；弹窗按钮不做全大写。使用说明第 7 步同步。
- README 重写为 下载 / 如何使用 / 组件来源 三段。

## 未发布（本地改动 46）

- README 重写为三段：下载 / 如何使用 / 组件来源。删除系统要求表、常见问题、注意、截图与动图（那批截图是旧界面），流程文案对齐现行三组件与四个区块。

## 未发布（本地改动 45）

- 「清理阻塞项（按顺序做）」改名「③ Dhizuku 设置」，「③ 清理遥测」顺延为「④ 清理遥测」，使用说明编号同步。

## 未发布（本地改动 44）

- 区块标题「② 激活」改为「② Shizuku 设置」。

## 未发布（本地改动 43）

- 点 ④ 时若 Shizuku 未运行，不再把「Shizuku 未运行，已打开 Shizuku。」写进 ② 的状态行（保留日志与 Toast）。

## 未发布（本地改动 42）

- 去掉 X Labs 幻实验室：删内置 APK（约 5.5 MB）、APPS 那行、签名指纹、版本检查（含 AList 目录查询）、关键词扫描项；安装列表变三项，使用说明与中英 README、THIRD-PARTY-NOTICES 同步。APK 从 11.5 MB 降到 6.96 MB。

## 未发布（本地改动 41）

- 去掉标题下副标题「四个组件已内置，装完用 Shizuku 激活 Dhizuku」，标题行补 16dp 下边距。

## 未发布（本地改动 40）

- 顶部副标题去掉「vivo / OriginOS 专用」，改为「四个组件已内置，装完用 Shizuku 激活 Dhizuku」。

## 未发布（本地改动 39）

- 去掉英文界面：删除右上角 `EN / 中文` 切换按钮与语言偏好，`Text` 只剩中文，四份长指引与操作流程的英文常量删除。README 去掉 English 链接。

## 未发布（本地改动 38）

- 按钮「配对并启动 Shizuku」改名「启动 Shizuku」，使用说明与中英 README 同步。

## 未发布（本地改动 37）

- 按钮「无线调试设置（启动 Shizuku 用）」改名「配对 Shizuku」，状态行里的指路文案同步。

## 未发布（本地改动 36）

- 点 ④ 后的提示改为「已打开 Dhizuku，请点击「激活（通过 Shizuku）」」（日志、状态、Toast 同步）。

## 未发布（本地改动 35）

- 「④ 用 Shizuku 激活 Dhizuku」点击后直接打开 Dhizuku（由它自己用 Shizuku 激活），本应用不再执行 dpm 命令；删除 `dhizukuIsOwner()`、`activationReason()`。

## 未发布（本地改动 34）

- 「打开 Dhizuku」恢复为激活动作，按钮写作「④ 用 Shizuku 激活 Dhizuku」，排在 ① 删除账户 / ② 重置原子隐私 / ③ 卸载豆包 之后。
- 复查用 DevicePolicyManager.isDeviceOwnerApp，失败按 dpm 原话给出中文原因。副标题、② 说明、向导第 4 步、README 中英同步。

## 未发布（本地改动 33）

- 去掉顶部橙色「下一步：…」提示条（nextView / updateNextHint），页面顶部只剩标题与副标题。
- 副标题改成「装完在 Dhizuku 里点启用」，② 区说明同步。

## 未发布（本地改动 32）

- 去掉顶部黄字提示条（hintView 与 hint()），原先的临时提示改为写日志。
- 七步流程整块从顶部移到最底部，标题「使用说明」。

## 未发布（本地改动 31）

- 「激活 Dhizuku」改为「打开 Dhizuku」：本应用不再执行 `dpm set-device-owner`，保留 ①②③④ 预检与阻塞项提示，通过后直接拉起 Dhizuku 由用户点启用；删除 ⑤⑥ 下发/复查、`activationFailureReason`、`snippet`、`dhizukuIsOwner`、`logPolicyFacts`。README 中英与向导第 4 步同步。

## 未发布（本地改动 30）

- 复查写日志时摘出 `dumpsys device_policy` 里 Device Owner / Profile Owner / Registered admins / admin= 几行，便于判断「工具箱说成功、Dhizuku 说未激活」到底卡在哪。

## 未发布（本地改动 29）

- 激活复查改用权威判断（DevicePolicyManager.isDeviceOwnerApp，退回 `dpm list-owners`），不再靠 `dumpsys` 文本里同时出现包名和设备所有者字样；复查后立即刷新 Dhizuku 状态行。

## 未发布（本地改动 28）

- 补回被误删的「打开遥测组件清理（设置里启动增强版）」按钮，③ 区恢复为一个按钮。

## 未发布（本地改动 27）

- 包名映射补充：`com.ss.android.ugc.aweme` → 抖音，另加极速版、火山版。

## 未发布（本地改动 26）

- 日志里的包名翻成应用名：账号所属应用不再显示 `com.larus.nova`，改为系统 label（豆包）。

## 未发布（本地改动 25）

- 回退区的「取消 Dhizuku 激活」改为「打开 Dhizuku」，只负责拉起 Dhizuku，撤销由用户手动点右上角菜单；删除 `revokeDhizuku()` 与确认弹窗。README 中英同步。

## 未发布（本地改动 24）

- 删除「额外包名」输入框与「加入清单并扫描」按钮，一并移除本机清单扫描与清单显示，③ 清理遥测只剩「打开遥测组件清理」一栏。README 中英同步。

## 未发布（本地改动 23）

- 「扫描并清理」改为「打开遥测组件清理」，本应用不再自己执行卸载/停用；顶部重复的同名按钮删除。
- 「加入清单并扫描」保留，只列清单不改动；README 中英同步。

## 未发布（本地改动 22）

- 扫描并清理遇到清不掉的项时，底部提示后自动打开「遥测组件清理」，由它的「增强版」处理受保护组件。

## 未发布（本地改动 21）

- 去掉「恢复已清理的组件」按钮及其恢复逻辑，README 中英两处同步删除该说明。

## 未发布（本地改动 20）

- 激活成功也弹底部提示「激活成功：Dhizuku 已是设备所有者」。
- 扫描并清理加底部提示：扫描完报命中几项，清理完报成功几项、失败几项。

## 未发布（本地改动 19）

- 修 `dpm list owners` 在新系统上变成未知命令的问题：先试 `dpm list-owners`，不通再退回旧写法。
- 日志收敛：命令输出走 brief()，遇到 help/usage 直接截断，只留前两条有效信息，不再刷屏。

## 未发布（本地改动 18）

- README 三张界面截图换成当前版本（① 安装组件 / ② 激活 / ③ 清理遥测与回退），地址带 `?v=20261222` 破缓存。

## 未发布（本地改动 17）

- 激活失败不再弹窗，改为底部 Toast 提示一句原因。
- 「卸载账号所属应用（N 个）」文字改黄色，按钮底色不变。

## 未发布（本地改动 16）

- 激活失败一律给弹窗：预检发现阻塞项也弹（列出还差几个用户/几个账号），dpm 失败弹原因；Shizuku 未运行、未授权给 Toast；弹窗打不开时退回 Toast。

## 未发布（本地改动 15）

- 「删除非机主用户」「卸载账号所属应用」改回普通灰色按钮，和下面对齐，不再黑底黄字。

## 未发布（本地改动 14）

- 「卸载账号所属应用（N 个）」改为黑底黄字，与绿色的「删除非机主用户」区分：一个是移除多余用户，一个是卸载应用（数据不保留）。

## 未发布（本地改动 13）

- 激活失败改成小窗：标题「激活失败」，正文是原因，带「复制日志」与「知道了」两个按钮；日志区同时保留原始输出。
- 失败后弹出来的清理按钮（删除非机主用户 / 卸载账号所属应用）标绿，和灰按钮区分开。

## 未发布（本地改动 12）

- 激活失败的兜底说明带上系统原话（dpm 输出第一行，超长截断），新增「设备已被判定为已初始化」的专用提示。

## 未发布（本地改动 11）

- 去掉「开启开发者选项（含步骤）」按钮：开发者选项没开时，点「无线调试设置」先弹出开启步骤，同一个入口两件事。

## 未发布（本地改动 10）

- 删掉「刷新安装状态」「重启本应用（刷新包信息）」两个按钮及其只用它们调用的方法：回到本页会自动重读安装状态，四行点一下即可重装。

## 未发布（本地改动 9）

- 配对、增强版这类一次性指引改到顶部提示行显示，不再挤进安装区盖住「刷新安装状态」「重启本应用」上方的文字；安装区只保留「首次安装需允许本应用安装未知应用」。

## 未发布（本地改动 8）

- README 使用章节按实际功能重写：① 安装组件（状态含义、刷新、重启、检查更新）、② 激活（开发者选项 → 无线调试 → 配对 → 清理阻塞项 → 激活，含失败提示）、③ 清理遥测（增强版、扫描清单、恢复、额外包名）、回退、日志文件位置。

## 未发布（本地改动 7）

- README 中英双份的 ② 步骤改为：开发者选项 / 无线调试 → 配对并启动 Shizuku → 清理阻塞项 → 激活 Dhizuku，与界面顺序一致。

## 未发布（本地改动 6）

- 「清理阻塞项」移到「激活 Dhizuku」按钮之前：先清账号与多余用户，再下发设备所有者，顺序与预检逻辑一致。

## 未发布（本地改动 5）

- **激活失败会说清原因**：把 `dpm set-device-owner` 的输出翻译成一句话——还有账号 / 还有其它用户 / 已存在设备所有者 / 找不到 Dhizuku 管理组件 / 厂商拒绝 / 命令无回显，激活区文字变红并弹一次提示，同时重新扫账号与用户，把对应的清理按钮露出来。
- Shizuku 未运行、未授权两种情况的状态文字改为橙色，不再和成功状态同色。

## 未发布（本地改动 4）

- ② 激活区按实际顺序排：开启开发者选项 → 无线调试设置 → 配对并启动 Shizuku → 激活 Dhizuku。开发者选项与无线调试是准备工作，排在拉起 Shizuku 之前。

## 未发布（本地改动 3）

- 主界面按步骤分区并编号：① 安装组件 → ② 激活 → ③ 清理遥测；页尾回退区改名「回退：停用 Dhizuku」，不参与主步骤编号。

## 未发布（本地改动 2）

- 界面和文档去掉「一键」这类表述：按钮改为「安装全部」「配对并启动 Shizuku」「激活 Dhizuku」「扫描并清理」，分区标题改为「激活」「清理遥测组件」，顶部提示与相关说明同步替换。

## 未发布（本地改动）

- README 中英双份改为陈述式写法：去掉“一键下发”“顺序不能错”这类口号式表述，只写适用范围、步骤和已知限制。

## 未发布（本地改动）

- **移除「一键开始（自动三步）」按钮及其说明文案**，主界面顶部只保留「下一步」提示条；自动串流程的逻辑（装组件 → 拉起配对 → 自动激活）一并删掉，各步骤按钮照旧。
- README 同步去掉该按钮的说法。

## v4.0（versionCode 41）

- **回滚上一版的四步流程改动**：界面文案、按钮位置、顶部提示恢复为 versionCode 38 的行为（7 条说明、「打开遥测组件清理」仍在激活区、「下一步」不含清理阶段）。流程不再改动。
- 保留 versionCode 40 的 CI 修正：再次推送时 Release 说明里的 versionCode 会同步更新。

## v4.0（versionCode 38）

- **加「一键开始」**：顶部一个蓝按钮，按 装组件 → 起 Shizuku → 激活 自动往下推；中途需要人做的（开无线调试、填配对码）停下等，做完回来自动接着走。
- **顶部「下一步」提示条**：一句话说明现在该按哪个按钮，随状态实时变（还差几个组件 / 启动 Shizuku / 激活 / 已就绪）。
- **配对结果监测**：拉起配对页后显示「正在等待配对结果…」并按秒计数，Shizuku 一跑起来自动进入激活；约两分钟没结果就停手给提示，不再无限等。
- README 操作说明压成三步，每步下方配对应界面截图；「应用内更新提示已是最新但网页版本更高」并入常见问题。

## v4.0（versionCode 36）

- **运行期鲁棒性加固**：崩溃兜底页与堆栈落盘（`CrashGuard`）、shell 输出并行读 + 20 秒超时 + 512 KB 截断、安装会话越界保护与字节数校验、更新包空间检查与短读检测、界面初始化失败降级页、四行状态逐行隔离。

## v4.0（versionCode 33）

- **版本名升到 4.0**：3.9 时期版本名固定，老版本只比版本名（3.9 vs 3.9）永远判为最新，应用内升级被锁死。改名到 4.0 后，老版本能正常识别出新版本并自行下载安装，不必手动重装。
- versionCode 继续由 CI 自动递增（本次 33）。
- 其余行为与 3.9（versionCode 32）一致：组件覆盖升级、应用内更新按 versionCode 与 SHA-256 双重判定。
- **幻实验室也参与组件版本检查**：它没有公开仓库，改查作者资源站（AList）的目录列表，从 `幻·实验室_5.0.apk` 这类文件名里取版本，与内置 5.0 比对；站点不可用或命名变化时静默跳过，不影响其它三项。
- **Android 9 上幻实验室显示「本机不支持（需 Android 10）」**：读内置包的 minSdk 与本机 API 比较，不够就整行灰显并从「一键安装全部」里跳过，不再先装一遍再报错。

## v3.9（versionCode 32）

- **修复应用内更新永远说「已是最新」**：以往只比版本名，版本名固定 3.9 时两边恒等，于是永远判定最新。现在先比 versionCode，版本号相同再比安装包的 SHA-256——线上文件和手机上这份不一致就提示「发现同一版本的新构建」，可覆盖安装。
- 「已是最新」的文案补上依据：`已是最新版本 v3.9（versionCode 32，与线上包一致）`。
- 下载页加一条说明：页面上的 versionCode 比手机里高时，需按页面重装一次，之后才能走应用内升级。

## v3.9（versionCode 30）

- **已装组件可识别为可升级**：安装器原先只判断「包在不在」，已装 1.6 时永远不会用内置的 1.7 覆盖它；现在比较内置包与已装包的 versionCode，落后就把四行状态标成「已安装 1.6 · 可升级到 1.7」，点「一键安装全部」直接覆盖升级（同签名，无需卸载）。版本号保持 30 不变，重发同一个 `v3.9`。

- **内置遥测组件清理升到 1.7**（versionCode 10，6,668,182 字节，SHA-256 `04eefc57…e3c287`）：新增权限配置引导页、组件隐私风险说明，修掉自动清理漏掉新组件的问题，补充摩托罗拉 / 联想 `com.motorola.regservice` 与华为 / 荣耀联通归属。只内置 1.7 一个包，不再保留 1.6。
- **最低系统改为 Android 9（minSdk 28）**：1.7 的 minSdk 就是 28，低版本装不上，工具箱跟着上移门槛，避免在 8.x 上停在「组件不兼容」。README 的「Android 8.0+」同步改成「9.0+」。
- `ComponentCheck` 里遥测组件的内置版本常量同步为 1.7，首页版本提示对 1.7 不再误报。

## v3.8（versionCode 29）

- **主线迁到 `3.8` 分支**：分支名与版本号对齐，仓库默认分支指向它。
- **推送即出包**：向任意分支推送都会构建并跑三道闸，APK 挂在 Actions run 的 artifact 里，不发版；只在推 tag（或手动 `publish=true`）时才创建 Release，避免分支提交污染发布记录。
- **同 ref 并发合并**：连续推送自动取消上一轮，只留最新一次构建结果。
- 应用界面与 3.7 一致，本版是分支基线包。

## v3.7（versionCode 28）

- **组件版本检查**：首页安装区会读 Shizuku（RikkaApps/Shizuku）、Dhizuku（iamr0s/Dhizuku）、遥测组件清理（eynnzerr/TelemetryCleaner）三个上游仓库的 `releases/latest`，与 assets 里内置的版本比大小；任一落后就显示一行「组件有新版本：遥测组件清理 1.6 → 1.7」，全是最新则不占位。先读跳转地址、失败再打 API，6 小时最多查一轮，结果写进偏好；没网时沿用上次结论。X Labs 幻实验室无公开仓库，不检查。
- **代码拆分**：`MainActivity` 2485 行 → 1828 行。抽出 `Text`（双语表）、`ShellRunner`（Shizuku 执行命令）、`UpdateManager`（查版本/下载/覆盖安装）、`Installer`（四组件会话安装与轮询），`MainActivity` 只留界面与接线。

## v3.6（versionCode 27）

- **中英双语界面**：右上角 `EN` / `中文` 一键切换，选择写入偏好，重启后保持；系统语言非中文时默认英文。全部界面文案、日志、对话框、Toast 都做了英文版。
- **四份长指引配英文版**：操作流程、删除账户、原子隐私系统、开发者选项。
- **新增「开启开发者选项（含步骤）」按钮**：直接给到「关于手机 → 软件版本号连点 7 次 → 开发者选项 → 无线调试」的路径，并能跳到关于手机页。
- **Shizuku 状态行识别开发者选项**：读 `Settings.Global development_settings_enabled`，未开且 Dhizuku 尚未成为设备所有者时，直接提示「开发者选项未开，无线调试在它里面」；已激活则不提示（设备所有者不看开发者选项）。

## v3.5（versionCode 26）

- **检查更新改走国内镜像**：优先读 `https://dhizuku-toolbox.pages.dev/latest.json`，失败再读 R2 的 `dhizuku-toolbox-latest.json`，两者都没有才回落到 GitHub API / Release 跳转。清单里有版本号、APK 地址、字节数与 SHA-256。
- **下载按线路依次重试**：清单地址 → GitHub Release，任意一条通即可；全部失败才报错。
- **下载后校验 SHA-256**：与清单比对不一致直接删包报错，避免装到被网关替换的文件。
- 下载失败提示改为指向 `dhizuku-toolbox.pages.dev`。

### 仓库维护

- 新增 Cloudflare Pages 下载页 `https://dhizuku-toolbox.pages.dev/`，页面含版本、体积、SHA-256 与三条下载线路。
- README 下载章节改为「下载页 + 三条线路」表格。

### 仓库维护

- 新增 Cloudflare R2 镜像直链，与 GitHub Release 同一文件、同一哈希，供 GitHub 访问不畅时使用。
- 修正 README 下载链接里残留的旧 tag 路径（文件名已指向 v3.4，路径还停在 v3.3）。

## v3.4（versionCode 25）

- **应用内更新**：安装区新增「检查更新」按钮。查询 GitHub Release 最新 tag（API 失败自动改读 `releases/latest` 跳转），比版本号、显示体积，确认后直接下载到应用缓存并用 PackageInstaller 会话覆盖安装，不再需要去网页手动下载。会话被拒时退回系统安装器，包走已有的 ApkProvider 通道。
- 包内新增 `INTERNET`、`ACCESS_NETWORK_STATE` 权限。

## v3.3（versionCode 24）

- **自适应图标**：补齐 mdpi→xxxhdpi 五档位图，新增 `mipmap-anydpi-v26` 自适应图标与 `roundIcon`，此前只有一张 192×192，桌面缩放会发虚。
- **构建脚本**：签名口令改为从环境变量 `KS_PASS` 读取，不再写死在脚本里；缺 keystore 时直接报错退出，不再自动生成一次性密钥。产物路径、密钥库路径、别名均可通过 `KS` / `OUT` / `KS_ALIAS` 覆盖。
- **仓库合规**：新增 `LICENSE`（MIT）与 `THIRD-PARTY-NOTICES.md`，附 Shizuku（Apache-2.0）、Dhizuku（GPL-3.0）、TelemetryCleaner（MIT）许可证全文。
- **文档**：README 加入界面示意图与「常见问题」对照表；组件下载改为 raw 直链；构建说明独立到 `docs/BUILD.md`。

### 仓库维护

- 构建说明从 README 移到 `docs/BUILD.md`。
- 修正仓库里的 `app/AndroidManifest.xml` 版本号（仍停留在 v2.6 / versionCode 17，与已发布包不一致）。

## 交付物

`Dhizuku工具箱.apk`：11 MB，包名 `com.toolbox.dhizuku`，versionCode 23，versionName 3.2，签名 SHA-256 `178ea3117d32f3bb003a8ffc63f9e3ec8a2c10fec250c508de613a7aeb4879cc`，与前几版同一签名库，可直接覆盖安装。

源码在本仓库 `app/`、`libs/`、`build.sh`；`keystore.jks` 不入库，签名口令由构建者自持。

## v3.2：补上配对码藏在通知里的坑 + 统一组件名

**配对码的坑。** vivo 上 Shizuku 弹「使用配对码配对设备」时看起来没有输入框，实际上输入框是一条被折叠的通知。流程卡第 2 步现在写明：给 Shizuku 开通知权限、关「静默通知」、开横幅，i管家放行自启动与后台高耗电；六位码出现后不要关系统弹窗，下拉通知栏展开 Shizuku 通知输入配对码，再回弹窗点「配对」。按钮提示文案同步改。

**组件名统一。** 该 APK 的实际 label 是 `X Labs`，此前界面写「幻·实验室」、文章写「X Labs 幻实验室」，三处不一致。现在统一为 **X Labs 幻实验室**（界面、README、文档一律如此）。

## v3.1：标明 vivo 专用

界面副标题改为「vivo / OriginOS 专用」，顶部流程卡最前面加了两行适配说明：清理步骤是按 vivo 的原子隐私系统与 vivo 账号结构写的，其它品牌要换成对应入口。

## v3.0：去掉"打开 Dhizuku"按钮

激活区只留一个入口——「打开遥测组件清理（设置里启动增强版）」。Dhizuku 自身的状态在激活区第一行已经实时显示（已激活 / 仅管理员 / 未激活），再放一个"打开 Dhizuku"按钮属于重复入口，容易和真正的下一步混淆，已删除。

## v2.9：第 6 步改成"在遥测清理里启动增强版"

上一版把这一步写成"打开 Dhizuku"，理解偏了。真正要操作的是**遥测组件清理**：进它自己的设置打开「增强版」，它才会走 Dhizuku 的权限；不打开只有 Shizuku 的普通权限，增强功能不生效。

改动：

1. 激活区按钮改为「打开遥测组件清理（设置里启动增强版）」，一键跳到该应用；激活成功后文案变为「① 打开遥测组件清理 → 设置 → 启动增强版」。
2. 另留一个「打开 Dhizuku（查看设备所有者状态）」，只用于核对状态。
3. 流程卡第 6 步与激活成功提示同步改写。

## v2.8：激活后要手动打开一次 Dhizuku

Dhizuku 的增强能力走的是它自己的 binder 服务，服务只有应用被打开后才会启动。之前激活成功就直接说"可以去用了"，实际用户不打开 Dhizuku，第三方应用连不上。

改动：

1. 激活成功时日志与状态行都改成「请手动打开一次 Dhizuku，服务起来后才能使用增强功能」。
2. 激活区新增「打开 Dhizuku（激活后必须手动打开一次）」按钮，一键跳到 Dhizuku 界面；激活成功后按钮文案变成「① 打开 Dhizuku（服务未启动）」。
3. 顶部流程卡补第 6 步：点「打开 Dhizuku」，停在界面上几秒再回工具箱。

## v2.7：文案调整

去掉卸载豆包确认弹窗里「会让当前对话中断」的表述，改为中性提示「卸载后需要重新安装使用」。README 与风险说明同步这一口径。

## v2.6：页面顶部加了从上往下的流程卡

按钮多了以后容易跳步、也容易不知道下一步该点哪。顶上新增一块灰底流程卡，六步讲清整条路径：

1. 四个组件装齐
2. 配对并启动 Shizuku + 授权
3. 清理阻塞项三步（删账户 → 重置原子隐私 → 卸载豆包）
4. 回顶部一键激活
5. 看状态行转绿即成功
6. 装回豆包；页尾停用按钮只在回退时用

## v2.5：删账户与重置原子隐私，都带手动指引

`pm clear` 能清掉第三方应用挂的账号，但 vivo 账号这类系统账号清不掉；`pm remove-user` 能移除额外用户，但原子隐私系统有守护，常会重建。所以这两个按钮改成「先给步骤，再给自动尝试」。

点开即弹出编号步骤：

- **① 删除账户**：设置→账户与同步 → 逐个账户 → ⋮ 移除账户；App 自带账号（豆包、微信）必须清数据或卸载；清完回来自动复查。
- **② 重置原子隐私系统**：设置→原子隐私系统 → ⋮ → 重置；找不到入口就走「桌面长按图标 → 应用信息 → 清除数据 → 关闭功能」；清完自动复查用户列表。

弹窗里的「自动尝试删除 / 自动移除该用户」按钮才执行 shell，之前能用的自动清理逻辑一条没少。

## v2.4：停用 Dhizuku 挪到页面最末

「取消 Dhizuku 激活」原来跟在①删账户②重置原子隐私③卸载豆包后面当第④步，位置有诱导性——它和那三步不是一类事：前三步是激活前的清障，它是激活后的回退。现在独立成页尾的「停用 Dhizuku」小节，按钮文案改为「取消 Dhizuku 激活（停止运行）」，避免误点和误以为要先做这一步。

清理阻塞项现在就是干净的三步：删账户 → 重置原子隐私系统 → 卸载豆包。

## v2.3：Dhizuku 运行状态行

激活区顶部现在有两行状态：Dhizuku 在上，Shizuku 在下，回到本页自动刷新。

Dhizuku 那行用系统 API 直接判定，不依赖 Shizuku 是否在跑：

- `DevicePolicyManager.isDeviceOwnerApp("com.rosan.dhizuku")` → 设备所有者
- `DevicePolicyManager.isAdminActive(...DhizukuDAReceiver)` → 已注册管理员但未拿到所有者

三态显示：**已激活运行中（设备所有者）**绿色 / **已注册为设备管理员，但还不是设备所有者**橙色 / **已安装，未激活**橙色，另带当前版本号。激活、撤销、切回本页都会即时刷新，不用再靠 `dpm list owners` 猜。

## v2.2：④ 取消 Dhizuku 激活

加在清理阻塞项最后一项，用来撤销 Dhizuku 的设备所有者身份（不卸载应用）。

两条路：

1. 先走 `dpm remove-active-admin com.rosan.dhizuku/.server.DhizukuDAReceiver`，之后用 `dpm list owners` 复查。
2. 厂商正式版系统常常只允许所有者自己移除自己（dpm 会报 `Attempt to remove non-test admin`），这时自动拉起 Dhizuku 的 `SettingsActivity`，在界面里点「取消激活 / 停用」——Dhizuku 作为所有者调用 `clearDeviceOwnerApp()` 是唯一一定成功的路径。

撤销成功后，Dhizuku 变成普通应用，可以把别的管理端设为所有者，也可以重新走一遍激活。

## v2.1：把三个阻塞项做成按钮（删账户 / 重置原子隐私 / 卸载豆包）

系统拒绝 `dpm set-device-owner` 的判定很死：**只要设备上存在任何账号，或除机主之外还有用户，就直接拒**。所以这三步不是可选优化，是必经流程。

1. **① 删除账户**——`dumpsys account` 列出全部账号，按账号 type（通常就是宿主包名）逐个 `pm clear` 连带清掉账号，再复查一遍。type 不对应已装应用的，日志会点名让你去「设置→账号」手动删。
2. **② 重置原子隐私系统**——它本质是额外用户。`pm list users` 找非机主用户，逐个 `pm remove-user`，复查看是否清干净；有残留再走 设置→原子隐私系统→重置。
3. **③ 卸载豆包**——豆包（`com.larus.nova`）自己挂着一个账号，不卸载无法激活。走 `pm uninstall --user 0`，识别 `Success` 判定是否真卸掉。

三个按钮都带二次确认弹窗。卸载后需要重新安装使用，所以顺序建议：① → ② → ③ → 立刻回工具箱点「一键激活」，激活成功后再把豆包装回来。

## v2.0：激活失败先给证据

「一键激活」跑不通时，最常见的是这四种：Shizuku 没运行、Shizuku 没授权、系统里已有别的设备所有者、还有额外用户/账号没清。之前日志只在界面里滚动，看不清也带不出来。

改动：

1. 日志区可长按选中，并新增「复制日志（反馈问题用）」按钮，一键拷走全文。
2. 激活前新增 `dpm list owners` 预检：系统里已有设备所有者会直接点明「一个设备只能有一个」，而不是等 dpm 报一串英文。
3. 每步的原始命令输出照原样打印，不再只写字面结论。

排查顺序（对着日志看）：

| 日志里出现 | 含义 | 处理 |
|---|---|---|
| Shizuku 未运行 | Shizuku 服务没起来 | 先「一键配对并启动 Shizuku」 |
| 本应用还没有授权 | Shizuku 权限没给 | 弹窗点「允许」 |
| 已有设备所有者 | 被别的管理端占位 | 先撤销原所有者 |
| 发现额外用户 | 双开/隐私空间用户存在 | 点「删除非机主用户」 |
| 系统账号 | vivo/应用账号未清 | 点「卸载账号所属应用」 |
| `unknown admin` | Dhizuku 没装或包名不符 | 重新安装 Dhizuku |

## v1.9：一键配对（能自动的都自动了）

「配对」是 ADB 的 SPAKE2 握手，配对码由系统生成、只在系统弹窗里显示，第三方应用读不到也代填不了——这是 Android 11+ 的硬限制，不是实现偷懒。所以 v1.9 把配对前后能自动化的部分全串起来，只剩「填 6 位码」：

1. 点「一键配对并启动 Shizuku」，先读 `Settings.Global.adb_wifi_enabled` 判断无线调试开没开。
2. 没开 → 直接跳到无线调试页面，提示打开开关后回来再点一次。
3. 已开 → 直接拉起 Shizuku 的配对页（`AdbPairingTutorialActivity`，失败退启动页 `StarterActivity`，再退主界面）。
4. 配对完回本页，Shizuku 状态行自动变绿，接着点「一键激活 Dhizuku」。

全程只有一次配对码要手输，之后 Shizuku 开机自启，不用再配。

### 如果配对实在过不去，用电脑 adb 一次性启动

USB 连电脑，开发者选项里开「USB 调试」，执行：

```
adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
```

Shizuku 起来后拔线即可，工具箱会自己识别。

## v1.8：一键激活前先把 Shizuku 拉起来

四个组件装齐后卡在「Shizuku 未运行」。非 root 启动 Shizuku 必须走无线调试：Shizuku 自己用 `AdbPairingService` 完成配对再拉起服务，这一步**没有第三方 API 可以代劳**（官方没有 starter 库，我查过 Maven 只有 api / provider / aidl / shared 四个坐标）。

所以「一键」做到能做的极限：

1. 「一键激活」检测到 Shizuku 未运行时，自动打开 Shizuku 并提示「用无线调试启动后回来再点一次」，不再是干等。
2. 激活区上方新增 Shizuku 状态行（已运行 / 未运行 / 未安装），每次回到本页自动复查。
3. 「启动 Shizuku」按钮先尝试直接进 Shizuku 的 `moe.shizuku.manager.starter.StarterActivity` 启动页，被导出限制拦住就退回 Shizuku 主界面。
4. 「无线调试设置」按钮直达开发者选项，省得自己翻。

完整启动路径：开「无线调试」→ 回 Shizuku 点「启动」→ 输入弹出的配对码 → 回到本工具箱，状态行变绿即可点「一键激活 Dhizuku」。

## v1.7：修两处真凶（系统不弹安装界面 + shell 一调用就崩）

10:54 的诊断日志把两件事钉死了。

### 一、点安装后系统毫无反应

`PackageInstaller` 的会话在需要用户确认时，只发 `STATUS_PENDING_USER_ACTION`，并且把安装界面塞在 `EXTRA_INTENT` 里——**必须由应用自己 `startActivity` 那个 Intent，系统不会自己弹**。原代码把这个状态当成“返回成功”直接略过，于是界面停在“安装中”，屏幕上什么都没有。

现在的处理：收到 `STATUS_PENDING_USER_ACTION` 就取 `EXTRA_INTENT` 加 `FLAG_ACTIVITY_NEW_TASK` 拉起安装界面，界面提示改为「系统安装界面已拉起，点「安装」即可」。另外加 25 秒兜底：一直等不到安装界面（后台启动 Activity 被系统拦），自动改走 `content://` + `ACTION_VIEW` 的系统安装器通道。

### 二、`NoClassDefFoundError: moe/shizuku/server/IShizukuApplication$Stub`

`dev.rikka.shizuku:api` 只是个壳，AIDL 接口体（`IShizukuService`、`IShizukuApplication` 等）在另外两个坐标里：`dev.rikka.shizuku:aidl:12.1.0` 与 `dev.rikka.shizuku:shared:12.1.0`。之前只喂了 api 与 provider，dex 里只剩引用、没有类，运行时一碰就崩。v1.7 把这两个 aar 的 classes.jar 一并打进 dex（已核验 `classes.dex` 内 `IShizukuService$Stub` 等 8 处符号齐全）。

这一处崩掉的后果不止诊断：一键激活里的 `pm list users`、遥测清理里的 `pm uninstall` 全都走 `Shizuku.newProcess`，同一个坑。

## v1.6：把“检测不到”变成可诊断、且不再阻断操作

现象：v1.4 自检显示 `queryAllPackages=已授予，可见包数=474`，但四个目标全部 `NameNotFoundException`，连包名本来正确的 `com.rosan.dhizuku` 也查不到。可见性没问题，问题在别处。

三处改动：

1. 「刷新安装状态」的诊断扩成一份完整体检：可见包数与权限、四个包的逐个查询结果、**按关键词（shizuku / dhizuku / shellbox / telemetry / labs）列出真实存在的相近包名**——包名再对不上会直接暴露；Shizuku 已授权时再用 `pm list packages | grep` 与 `pm path` 走 shell 核一遍，这条路不受包可见性影响。诊断跑在后台线程，不卡界面。
2. 新增「重启本应用（刷新包信息）」按钮。用 AlarmManager 延时拉起自己再 kill 当前进程，用来排除“包管理器缓存未刷新”这种可能。
3. 一键激活不再被包检测拦住。检测不到 Dhizuku 时只打一句提示就继续下发 `dpm set-device-owner`——如果确实没装，系统会直接报 unknown admin，反而是最直接的证据。

## v1.5 修复：包名写错（结果码 4 与状态误判同源）

真凶找到了。Shizuku 的实际包名是 `moe.shizuku.privileged.api`，之前代码里写的是 `moe.shizuku.manager`（那是它的权限前缀，不是包名）。后果有两个：

1. `getPackageInfo("moe.shizuku.manager")` 永远抛 `NameNotFoundException`，界面一直显示待安装。
2. 安装会话里 `setAppPackageName()` 填的包名和 APK 真实包名不一致，系统判为 `STATUS_FAILURE_INVALID`，也就是结果码 4。

四个包的真实包名已逐个用 aapt2 核对：

| 显示名 | 真实包名 | 版本 |
|---|---|---|
| Shizuku | moe.shizuku.privileged.api | 13.6.0 |
| Dhizuku | com.rosan.dhizuku | 2.13.1 |
| 幻·实验室 | com.itos.shellbox | 5.0 |
| 遥测组件清理 | com.eynnzerr.telemetrycleaner | 1.6 |

另外两个包名本来就是对的，只有 Shizuku 写错。清单里的 `<package>` 声明同步改正。

注意 `moe.shizuku.manager.permission.API_V23` 这个权限名没改，它确实是 Shizuku 用签名保护的权限，和包名不同。

## v1.4 修复：装完了还显示待安装

原因有两层，都改成兜底：

1. **包可见性**。Android 11 起应用默认只能看到自己声明的包，`getPackageInfo` 查不到其他应用会抛 `NameNotFoundException`，代码把它当成“未安装”。清单里除了四个 `<package>`，新增按 `MAIN`/`LAUNCHER` 的 `<intent>` 声明，凡有启动图标的包一律可见，不再依赖系统是否真的落实 `QUERY_ALL_PACKAGES`。
2. **状态刷新时机**。原来只在 `onResume` 刷新，从系统安装器返回时不一定会触发。现在补了 `onWindowFocusChanged`，焦点回到本页就刷新一次。

界面改动：安装区多一个「刷新安装状态」按钮，点它会重扫四个包的版本号，并把自检结果写进日志——`QUERY_ALL_PACKAGES` 是否授予、当前可见包数量、每个包的查询结果。状态文字也变成「已安装 1.4」这种带版本号的形式，一眼能看出装的是哪个版本。

如果日志里显示某个包「查不到（NameNotFoundException）」但系统设置里确实装了，那就是系统仍在限制可见性，把那段日志发我，我换用 Shizuku 的 `pm list packages` 做检测。

## v1.3 修复：安装返回结果码 4

现象：v1.1 上点安装后 Shizuku 一直停在「安装中」，提示「系统返回结果码 4」。4 是 `STATUS_FAILURE_INVALID`，即系统认为会话里的 APK 无效。

排查结论：打包进 assets 的 APK 与原始文件 MD5 完全一致，包本身没问题。问题在会话写入——写完只 `flush()` 就提交，未调用 `Session.fsync()`，系统解析时可能读到尚未落盘的半截文件。

改动两处：

1. 写入后先 `session.fsync(out)` 再 close，补齐落盘。
2. 加备用通道：会话被拒时自动改用 `content://` 把同一个包交给系统安装器（新增 `ApkProvider`，authority `com.toolbox.dhizuku.apk`）。界面上会显示「改用系统安装器」并直接跳转，装完返回自动继续下一个。

另外把结果码翻成人话：2 被拦截、3 已取消、4 无效或解析失败、5 签名冲突、6 空间不足、7 不兼容、8 超时。

## v1.2 新增：一键清理遥测组件

内置 21 个候选包名，覆盖 vivo / 小米 / 华为 / 荣耀 / OPPO 一加 / 魅族 / 努比亚的设备注册与遥测上报组件，vivo 上主要是 `com.vivo.devicereg`（设备注册）和 `com.vivo.abe`（行为分析）。参考的清单来源是捆装 Telemetry Cleaner 里的包名族与业界常见项。

点「扫描并一键清理」：

1. `pm list packages` 取当前已装集合，`pm list packages -u` 取含已卸载的用户空间集合。
2. 两个集合交叉判断每项状态：待清理 / 已清理 / 本机没有。清单先显示在卡片里，本机没有的直接不列。
3. 对「待清理」逐项跑 `pm uninstall --user 0`；返回不是 Success 时退到 `pm disable-user --user 0`，两边都失败算失败项。
4. 收尾统计成功与失败数，失败项单独提示需要 Root 或设备所有者。

「恢复已清理的组件」对已卸载项跑 `cmd package install-existing`，失败则试 `pm enable`。

底部输入框可临时加一个不在清单里的包名，加入后立刻扫描，不动手。

## 已知边界

- `pm uninstall --user 0` 只是当前用户的卸载，`install-existing` 可以完全恢复，不是真删系统分区。
- 受系统保护的组件（部分设备的 regservice 会挂设备管理）会两项都失败，日志里有原始返回。
- 清理 `com.vivo.devicereg` 后，vivo 账号相关的设备注册、部分云服务校验可能异常；这是它的实际作用，不是 bug。介意就只清 `com.vivo.abe`。
- 仍然需要 Shizuku 在运行并已授权，理由同上一节。

## v1.1 新增：一键激活

点「一键激活 Dhizuku」后按顺序跑：

1. `Shizuku.pingBinder()` 判断 Shizuku 是否在运行；未运行直接提示去启动。
2. `checkSelfPermission()` 判断授权；未授权就弹 Shizuku 授权框，允许后再点一次。
3. `pm list users` 解析 UserInfo，列出非 0 的用户（应用分身、原子隐私系统留下的用户）。
4. `dumpsys account` 解析 `Account {name=..., type=...}`，列出 type 对应的包名。
5. 两项都干净时执行 `dpm set-device-owner com.rosan.dhizuku/.server.DhizukuDAReceiver`，再用 `dumpsys device_policy` 复查是否出现 Dhizuku。
6. 有任何阻塞项时给出两个补充按钮：`pm remove-user <id>` 逐个删非机主用户；或对账号所属包拉起系统卸载页（应用内账号只能靠卸载消失）。

全过程输出打在页面底部的黑底等宽日志里，包括每条命令的原始返回。

## 做不到的部分

- **Shizuku 启动无法自动化。** 无线调试配对必须由人输入六位码，且重启后要重来。所以「一键」的起点是 Shizuku 已运行。
- **账号不能由命令删除。** `dumpsys account` 没有对应的 remove 子命令，只能卸载注册该账号的应用。
- **vivo 可能拦 `pm remove-user`。** 原子隐私系统的用户如果被系统保护，命令会返回失败，日志里能直接看到错误码。

## 技术要点

- Shizuku 走的是 `dev.rikka.shizuku:api:12.1.0` + `provider:12.1.0`。13.x 移除了 `Shizuku.newProcess`，要用 13.x 就得自己写 AIDL 对接服务端，所以这里锁 12.1.0；Shizuku 13.6.0 服务端向下兼容 12 客户端。
- 清单里声明了 `rikka.shizuku.ShizukuProvider`，authority `com.toolbox.dhizuku.shizuku`，权限 `INTERACT_ACROSS_USERS_FULL`，并申请 `moe.shizuku.manager.permission.API_V23`。
- 用 aapt2 + javac + d8 + apksigner 直接构建，不联网、不需要 Gradle。工具链在 `/home/user/.cache/android-build/sdk`。

## 已验证与未验证

已验证：编译通过，d8 把 Shizuku 两个 jar 一起打进了 dex（`rikka/shizuku/ShizukuProvider`、`newProcess` 均在），provider 与权限正确写进二进制清单，v2/v3 签名通过，versionCode 2 可覆盖 1。

未验证：没有真机，`dpm`、`pm remove-user`、Shizuku 授权弹窗的实际行为都没跑过。已知两个风险：vivo 上 Shizuku 授权弹窗可能被后台限制吞掉；`dumpsys device_policy` 的字符串格式在部分定制系统不同，导致第 6 步复查误判（此时以 Dhizuku 应用内状态为准）。

## 构建

```bash
cd 工具箱源码 && bash build.sh
```

依赖 `ANDROID_SDK_ROOT`（默认 `/home/user/.cache/android-build/sdk`）。