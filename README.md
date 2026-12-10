<p align="center"><img src="src/main/resources/icons/app-128.png" width="88" alt="Relax Reminder icon"></p>

<h1 align="center">久坐小助手 · Relax Reminder</h1>
<p align="center">让工作有节奏，让休息成为习惯。</p>
<p align="center">
  <a href="https://github.com/aevorineon/relax-reminder-tool/actions/workflows/ci.yml"><img src="https://github.com/aevorineon/relax-reminder-tool/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="https://github.com/aevorineon/relax-reminder-tool/releases"><img src="https://img.shields.io/github/v/release/aevorineon/relax-reminder-tool" alt="Latest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-blue" alt="Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Java-25-527E99" alt="Java 25">
  <img src="https://img.shields.io/badge/Windows%20%7C%20macOS%20%7C%20Linux-desktop-82ba86" alt="Desktop platforms">
</p>
<p align="center"><a href="#下载与运行">下载</a> · <a href="#功能">功能</a> · <a href="#自动升级">自动升级</a> · <a href="#开发">开发</a> · <a href="#star-history">Star History</a></p>

久坐与喝水双提醒桌面应用，使用 JavaFX 构建。无需注册，设置和记录保存在本地 SQLite；应用自带 Java 运行时。

`master` 维护 2.0 系列；`1.0` 分支保留原主干历史版本，已停止维护。

## 界面

| 专注绿洲 | 清透日常 |
| --- | --- |
| ![深色界面](doc/screenshots/dark.png) | ![浅色界面](doc/screenshots/light.png) |

截图来自实际应用；统计和提醒记录不会预填演示数据。

## 功能

- **双提醒**：独立的久坐、喝水计时，开始、暂停、恢复、延后、跳过和完成。
- **尊重专注**：工作时段、工作日/周末、午休免打扰、离开重置、全屏暂缓、临近提醒合并。
- **三种提醒**：可拖动轻量卡片、全屏覆盖、右下角通知；多屏时提示卡片仍位于主屏中心。
- **双主题**：太阳/月亮切换，自绘圆角窗口、菜单、日历、提示与升级界面。
- **轻缓提示音**：三段约 10 秒的原创和弦，本地 WAV/AIFF/AU、试听和音量滑块。
- **真实数据**：日期范围搜索、分页、CSV 导出；活动、饮水、完成率、休息时长、达标天数与延后/跳过统计。
- **托盘与登录启动**：托盘开始、暂停、设置、关于、退出；只修改当前用户的启动项。
- **更新与恢复**：GitHub Release 检查、进度、SHA-256 校验、安装重启和启动失败回滚。

## 下载与运行

从 [GitHub Releases](https://github.com/aevorineon/relax-reminder-tool/releases/latest) 下载与你的系统、CPU 对应的文件：

| 平台 | 便携包 / 自动升级包 | 原生安装包 |
| --- | --- | --- |
| Windows x64 | `RelaxReminder2-版本-windows-x64.zip` | MSI |
| macOS Apple Silicon | `RelaxReminder2-版本-macos-arm64.zip` | DMG |
| macOS Intel | `RelaxReminder2-版本-macos-x64.zip` | DMG |
| Linux x64 | `RelaxReminder2-版本-linux-x64.zip` | DEB |

ZIP 需完整解压。Windows 运行 `RelaxReminder2/RelaxReminder2.exe`；macOS 打开 `RelaxReminder2.app`；Linux 运行 `RelaxReminder2/bin/RelaxReminder2`。不要只复制 EXE，也不要把不同 CPU 的运行时混用。

关闭主窗口后，如当前桌面支持托盘，应用继续运行；从托盘选择“退出”彻底结束。没有托盘的桌面环境，关闭按钮会退出应用。

### 平台能力

| 能力 | Windows | macOS | Linux |
| --- | --- | --- | --- |
| 基础提醒、双主题、记录、统计、提示音 | 支持 | 支持 | 支持 |
| 登录启动 | 当前用户 Run 注册表项 | 用户 LaunchAgent | XDG autostart |
| 全屏/空闲探测 | 原生 API | CoreGraphics | X11 工具可用时支持 |
| 自动升级 | 可写应用目录 | 可写应用目录 | 可写应用目录 |
| 托盘 | 系统托盘 | 系统状态栏可用时 | 依赖桌面托盘支持 |

Linux X11 可安装 `x11-utils` 和 `xprintidle`；Wayland 不提供统一的跨应用全屏/空闲探测权限，相关检测会降级，不影响普通定时提醒。macOS/Linux 的原生构建与启动检查由对应平台 CI 执行，本地 Windows 验证不能替代这些检查。

当前发布脚本没有配置 Apple Developer 签名、公证或 Windows 商业证书。系统可能要求确认开发者来源；正式分发可在 CI 中增加组织自己的签名流程。系统级只读安装目录不尝试提权替换，请使用系统安装包更新或移动到用户可写目录。

## 第一次使用

1. 在基础设置中设置工作时段和提醒间隔，保存后点击“开始提醒”。
2. 通过右上角菜单检查更新；在高级设置中选择提醒形式、提示音和音量。
3. 手动记录喝水，或完成提醒后自动记入对应记录；统计从这些实际操作计算。

新配置默认每坐 30 分钟活动 3 分钟，办公饮水目标 1200 ml、每小时 150 ml。已有设置不会被新版覆盖，可通过“使用办公推荐值”主动回填并保存。它是可调整的办公起点，不是适用于所有人的医学处方或全天饮水需求。[短休息参考](https://www.va.gov/WHOLEHEALTHLIBRARY/docs/Taking-Breaks.pdf) · [饮水习惯参考](https://www.nhs.uk/live-well/eat-well/food-guidelines-and-food-labels/water-drinks-nutrition/)

## 自动升级

更新地址随构建时的 GitHub 仓库注入，派生仓库不会继续从上游获取可执行文件。

1. 应用读取当前仓库稳定 Release 中的 `update.properties`，仅接受更高的 `x.y.z` 版本。
2. 下载对应系统及架构的 ZIP，流式检查大小与 SHA-256；不从任意第三方 URL 下载。
3. 校验后展开到应用旁的独立临时目录，拒绝越界路径、重复文件和超限内容。
4. 点击“安装并重启”后，助手在应用目录之外等待旧进程退出，将旧目录备份，再替换、启动新版本；不会继承并占住待替换目录。
5. 同时校验包内实际版本和新进程回执中的版本。回执缺失或版本不符时恢复旧目录并提示失败；成功确认后清理旧备份，暂时被系统占用时在下次启动重试。失败目录保留便于排查。

自动检查或下载失败时，更新窗口仍提供“手动下载”“复制下载地址”和“安装本地更新包”。从同一发布页下载本平台 ZIP 和 `update.properties` 后即可离线校验安装；用户下载的原 ZIP 不会删除。也可退出应用，将完整 ZIP 解压到新目录后运行，设置和记录继续使用原用户数据目录。

成功安装后会移除搬空的 `.RelaxReminder2-update-UUID` 解包目录。此处只删除空目录，保留仍有内容的待安装包与未知目录。

更新不移动数据库。开发运行、被改名的应用根目录或无写权限的系统安装目录不会自动替换。`SHA256SUMS` 用于下载完整性检查，不等同于发布者代码签名。首次稳定 Release 需要包含四个平台包和更新清单；旧发布没有清单时应用显示无可用更新。

## 数据与隐私

数据目录为 `~/.relax-reminder/v2/`，其中 `reminder.db` 保存设置与记录，`updates/` 保存升级状态和日志。除用户开启的 GitHub 更新检查/下载外，应用不上传提醒记录或设置。

记录只保留最近一个自然月，启动及跨日自动清理，统计使用相同保留范围。休息时长为实际经过秒数；完成率不含手动饮水和延后操作；饮水达标天数按当前目标计算。修改目标后，达标统计会重新计算。

## 开发

需要 **JDK 25、Maven 3.9+**。构建、校验与发布只使用 Java、Maven 及系统原生工具。

```sh
mvn javafx:run
mvn clean jfx:package exec:exec@distribution exec:exec@smoke
```

原生应用由 [`io.github.lxwise:jfx-maven-plugin`](https://github.com/aevorineon/jfx-maven-plugin) 构建，使用 `1.1.1`，通过 `addModules` / `jlinkOptions` 精简运行时。`jfx:package` 已包含 Maven `package` 生命周期，无需在前面再次运行 `package` 或 `test`。

`distribution` 将插件产物整理为固定的 `dist/RelaxReminder2`（macOS 为 `.app`），生成升级 ZIP 与分平台校验信息；`smoke` 验证自带运行时的普通启动和登录启动。输出位于所选构建目录的 `release/` 下，构建工具不进入应用 JAR。

需要 MSI / DMG / DEB 时，在构建并检查应用镜像后执行：

```sh
mvn exec:exec@installer
```

安装器复用插件已经构建并裁剪的应用镜像，不会重新生成第二份运行时。默认输出统一为 `target/desktop/dist` 和 `target/desktop/release`。重新打包前退出本地应用；也可通过 `"-Dreminder.buildDirectory=target/另一个目录"` 使用独立输出目录。

Windows 需 WiX，Linux DEB 需 fakeroot。Linux 无桌面环境使用 `xvfb-run -a` 包裹启动 JavaFX 界面的命令；开发与 CI 的登录启动校验还需 `desktop-file-utils`、`libglib2.0-bin`。构建入口统一为 Maven，不再保留重复的 Windows 打包包装脚本。

### 项目结构

```text
src/main/java/com/lxwise/reminder/
  gui/controller/    页面与主窗口装配
  gui/components/    日历、主题开关等组件
  gui/               全屏、托盘、窗口栏、关于、更新界面
  core/              查询规则、时段、统计口径
  db/                SQLite 与缓存
  model/             设置默认值、记录、日期范围
  update/            版本、下载校验、升级助手调度
  utils/             平台适配、消息、交互动效、提示音
    startup/         当前用户的跨平台登录启动注册
src/main/resources/  FXML、CSS、SQL、音效、图标、升级助手
src/build/java/      JDK 构建辅助工具（产物整理、校验与启动检查）
.github/workflows/  四构建环境 CI、聚合发布
```

### 发布

CI/Release 共用 `desktop-build.yml`，在 Windows x64、Linux x64、macOS Intel / Apple Silicon 上原生构建。CI 自动取消同一分支的过期构建；Release 额外生成安装器，只有全部平台成功后才汇总更新清单。上传完成前保持 Release 为草稿，不覆盖已公开版本。

CI 的 Linux 构建使用 Google Cloud 托管的 Maven Central 公共镜像，避免共享 runner 遇到 Central 下载限流。配置仅通过 CI 的 `MAVEN_ARGS` 注入，开发机 Maven 配置不受影响。

1. 修改 `pom.xml` 版本为稳定的 `x.y.z`，运行原生启动自检并更新说明。
2. 推送匹配的标签，例如 `v2.1.3`；标签必须与包内版本一致。
3. Release 工作流上传 ZIP、原生安装包、`update.properties` 与 `SHA256SUMS`。

`workflow_dispatch` 在分支上只执行构建验证，不创建公开 Release。派生仓库构建时传 `"-Dgithub.repository=owner/repo"`；CI 自动使用 `${{ github.repository }}`。

### 登录启动

在打包后的应用高级设置中启用，下一次登录自动开始提醒。托盘创建成功后隐藏主窗口；系统没有托盘时保留主窗口，避免程序无法找回。开发模式不注册临时类路径。

Windows 使用当前用户的 `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`，不经过命令行脚本，支持中文、空格和特殊字符路径，并迁移旧版 CMD 启动项。macOS 使用 `~/Library/LaunchAgents/com.relaxreminder.app.plist`，限定图形登录会话，不设置退出后自动重启。Linux 使用 `$XDG_CONFIG_HOME/autostart`，变量为空或不是绝对路径时回退到 `~/.config/autostart`，遵循 Desktop Entry 的双层转义规则。

取消选项会删除本应用的用户级启动项，无需管理员权限。移动应用后重新打开会更新仍存在的启动项；用户在系统中删除的启动项不会自动重建，Linux 的 `Hidden=true` 和 GNOME 禁用标记也会保留。Windows 任务管理器、macOS 登录项或 Linux 桌面的禁用策略仍由系统管理；设置页显示本应用的注册状态，不能替代系统的运行许可。

## 性能设计

设置常驻小型缓存，记录写入后才失效；平台探测在后台限频执行。内置约 10 秒的提示音由项目合成，音效播放后释放原生 Clip。全屏背景使用两层渐变和七个柔边圆圈，共用 24 fps 时间轴；倒计时归零或窗口关闭时停止，不使用整屏模糊滤镜。删除旧视频与媒体框架依赖，使用 jlink 精简运行时；更新下载与 ZIP 展开均使用固定缓冲区，不把整个包放入内存。

JavaFX 图形、线程和原生库内存不计入 JVM 堆上限；实际占用随系统、分辨率和桌面环境变化，不承诺固定内存数字。

隐藏到托盘或最小化超过 3 秒后释放可重建的概览、记录和统计页面，以及记录读取缓存，回到前台再重建；未保存的设置页输入继续保留，后台提醒照常计时。运行时使用 C1 编译、16 MB 初始堆和较低空闲堆比例，减少常驻开销，峰值堆上限仍为 160 MB；不会通过定时强制 GC 或清空进程工作集伪造低占用。

## 贡献与反馈

欢迎提交 [Issue](https://github.com/aevorineon/relax-reminder-tool/issues) 或 Pull Request。问题请附系统/CPU、应用版本、复现步骤；升级问题附 `updates/install.log`，发布前请检查日志不含个人路径。

项目主页：[GitHub](https://github.com/aevorineon/relax-reminder-tool)、[Gitee](https://gitee.com/aevorineon/relax-reminder-tool)。README 参考了开源 JavaFX 项目常见的功能、预览、安装、构建和贡献结构；[GemsFX](https://github.com/dlsc-software-consulting-gmbh/GemsFX) 和 [Star History](https://github.com/star-history/star-history) 提供了文档组织与图表嵌入参考。

## Star History

[![Star History Chart](https://api.star-history.com/svg?repos=aevorineon/relax-reminder-tool&type=Date)](https://star-history.com/#aevorineon/relax-reminder-tool&Date)

## License

[Apache License 2.0](LICENSE)
