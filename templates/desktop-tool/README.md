# JavaFX 桌面工具模板

基于久坐小助手 2.1.4 的桌面框架整理，可独立运行、独立打包、独立发布。模板应用初始版本为 1.0.0，包含欢迎页与一个真实读写本地设置的功能示例。

框架已包含双主题、自绘圆角窗口与菜单、单实例锁、系统托盘、SQLite 设置存储、Windows/macOS/Linux 登录启动、自动更新与手动更新、本地包校验、失败回滚、成功后旧目录清理、Maven 原生打包和 GitHub 发布流程。没有久坐或喝水业务，也没有原项目的用户数据、Git 历史、构建产物或个人开发配置。

## 1. 用它创建一个新工具

使用提供的模板 ZIP，解压到一个独立目录，例如 `D:/workfile/port-kit`。ZIP 只包含源码和必要资源，不包含 target。也可以复制本目录的源码；已经在这里构建过时，不要把 target 一起复制过去。

用 IDE 打开新目录的 pom.xml，需要 JDK 25、Maven 3.9+。在 pom.xml 中完成一次性身份设置：

| 配置 | 示例 | 作用 |
| --- | --- | --- |
| artifactId | port-kit | Maven 项目标识、核心 JAR 与 Linux 包名，建议小写字母/数字/短横线 |
| version | 1.0.0 | 软件版本，不带 v，正式更新使用 x.y.z；跨平台打包的首段大于 0 |
| tool.displayName | 端口工具 | 窗口、导航、关于等位置显示的名称，可用中文，保持单行 |
| tool.launcher | PortKit | 原生启动器与发行目录名称，只用英文字母、数字、下划线、短横线，首位为字母 |
| tool.id | com.yourname.portkit | 应用唯一 ID、macOS 登录项、Windows 注册表项；安装器升级标识也由它稳定生成 |
| tool.dataDirectory | .port-kit | 用户主目录下的数据目录，不能与其他工具共用 |
| tool.vendor | YourName | 原生包的开发者名称 |
| github.repository | yourname/port-kit | 自己的 GitHub 仓库；不要保留示例值或指向原应用 |
| tool.updateNotes | 优化端口扫描体验。 | 应用内更新摘要，构建时写入清单 |

tool.id、tool.launcher 和 tool.dataDirectory 在同一个工具后续升级时保持稳定，新工具则使用新的值。更换工具名称不需要批量替换框架 Java 类里的字符串。Java 包默认使用 com.example.desktop，可以保留；如果要改包名，需同步源码路径、FXML 路径及主类配置。

桌面图标暂时沿用基础项目的图标。创建自己品牌时替换 `src/main/resources/icons/` 的 PNG、ICO、ICNS 和 SVG，保持文件名与尺寸用途即可，POM 已按平台选择图标。

在新项目目录运行：

```powershell
mvn javafx:run
```

数据保存在 `用户主目录/你的 tool.dataDirectory/settings.db`，不会读取久坐小助手的 `.relax-reminder/v2/`。

## 2. 新增功能只需要实现一个页面并注册

业务页面放在 `src/main/java/com/example/desktop/pages/`，实现 ToolPage。例如新增 MyToolPage.java：

```java
package com.example.desktop.pages;

import com.example.desktop.core.PageContext;
import com.example.desktop.core.ToolPage;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public final class MyToolPage implements ToolPage {
    @Override public String title() { return "我的功能"; }

    @Override public Node build(PageContext context) {
        Label result = new Label("等待执行");
        Button execute = new Button("执行");
        execute.getStyleClass().add("primary");
        execute.setOnAction(event -> context.background(
                () -> runMyFunction(),
                result::setText));
        VBox card = new VBox(18, result, execute);
        card.getStyleClass().add("card");
        return card;
    }

    private String runMyFunction() {
        // 只编写自己的扫描、查询、转换等逻辑，不在这里操作 JavaFX 控件。
        return "功能执行完成";
    }
}
```

然后在 pages/ToolCatalog.java 的列表中加入：

```java
public static List<ToolPage> pages() {
    return List.of(new HomePage(), new MyToolPage());
}
```

导航会自动出现。AppShell、托盘、主题、单实例、更新器及打包工具通常不需要修改。ExamplePage 是框架使用示例，接入自己的页面后可以从列表移除并删除。

## 3. FXML、CSS、数据和后台任务

- **FXML**：现成的 ExamplePage.java 与 `src/main/resources/com/example/desktop/pages/ExamplePage.fxml` 演示了分文件布局。FXML 的 fx:id 对应 Java 的 @FXML 字段，FXMLLoader.setController 注入页面实例。
- **CSS**：`css/themes.css` 管理两套颜色，`css/style.css` 管理公共组件。页面使用 card、heading、muted、button、primary 等类，不把主题颜色硬写进业务逻辑。
- **设置**：在 FX 线程使用 `context.preferences().get("myFeature.key", "默认值")` 和 put 保存字符串。新增业务表时，在 db 包中实现独立的数据访问类；不要从后台线程共享 PreferenceStore 的 JDBC 连接。
- **耗时工作**：使用 `context.background(计算, 成功回调)`。计算在虚拟线程执行，成功回调自动回到 FX 线程；异常显示主题提示。离开页面后框架取消任务并忽略迟到回调，业务代码也应尊重中断或提供超时。
- **消息与链接**：`context.message("说明")` 显示主题提示，`context.openUrl("https://...")` 打开浏览器。
- **应用设置**：登录启动和启动时检查更新由 AppShell 提供。开发运行不能注册 IDE 临时路径，登录启动需在原生发行包中验证。

默认示例页会把执行次数写入真实 SQLite，重新打开仍可恢复；它没有预填业务演示数据。框架也没有常驻业务计时器，新工具按需要添加自己的调度。

## 4. 本地打包

退出正在运行的原生应用后执行：

```powershell
mvn clean jfx:package exec:exec@distribution exec:exec@smoke
```

默认输出 `target/desktop/dist/你的启动器名/`，macOS 为 `.app`；ZIP 和更新信息在 `target/desktop/release/`。运行完整目录，不要只复制 EXE。smoke 会用独立用户目录检查普通启动和登录启动，不创建真实托盘或修改真实登录项。

需要系统安装包时继续执行：

```powershell
mvn exec:exec@installer
```

Windows MSI 需 WiX，Linux DEB 需 fakeroot，Linux 无图形桌面用 xvfb-run 运行界面检查。使用 `-Dtool.buildDirectory=target/其他目录` 可以选择独立输出；同一次构建的 distribution、smoke、installer 应使用同一目录。保持 `io.github.lxwise:jfx-maven-plugin` 的发布坐标，项目更名不等于插件更名。

## 5. 在自己的 GitHub 仓库发布

把解压目录作为独立项目管理。它没有 .git，需要时自行初始化，并在 GitHub 创建自己的仓库：

```powershell
git init -b master
git add -A
git commit -m "chore: initialize desktop tool"
git remote add github https://github.com/你的用户名/你的仓库.git
git push -u github master
```

保留 `.github/`：CI 会验证四个平台，Build and Release 会生成对应 ZIP 和 MSI/DMG/DEB。先确认 master CI 成功，再按 pom.xml 的实际版本创建标签。例如项目版本 1.0.0：

```powershell
git tag -a v1.0.0 -m "Release v1.0.0"
git push github refs/tags/v1.0.0
```

等待四个平台 build 和 publish 全部成功，再检查自己的 Release 页面。只推送代码或在 master 上手动运行工作流不会自动创建正式发布。不要在原来的久坐小助手仓库中给这个模板打 v1.0.0 标签；应先建立新工具的独立仓库。

更新清单、包名、用户数据目录、登录项及安装器身份由本项目配置生成。Windows 安装器的升级 UUID 随 tool.id 稳定生成，不沿用原应用的 UUID。后续升级不改变这些身份，只增加项目版本并推送相应新标签。已公开版本不覆盖，用更高版本发布修复。

目前没有配置商业代码签名或 Apple 公证；需要正式签名分发时接入自己的证书和 CI Secrets。凭据不写入源码或 POM。

## 6. 更新与回滚的共用行为

默认使用自己的 GitHub 稳定 Release。网络失败时可打开下载页、复制地址，或选择已下载的本平台 ZIP 和同版本 update.properties 完成离线校验安装。用户原 ZIP 不会被删除。

助手等待旧应用退出、备份旧目录、替换并启动新版。只有版本回执确认后，才清理属于本应用且版本更旧的备份；失败时仍可回滚，`.failed-*` 留作排查。Windows 旧启动器只读位会在备份清理时处理，暂时被占用的文件下次启动重试。符号链接、连接点和不属于本应用的目录不作为清理目标。

模板自身支持的升级协议和基础框架来自 2.1.4；新业务的兼容性、数据迁移和系统权限仍需自行实现和验证。Wayland、系统托盘支持和只读系统安装目录等限制与底层桌面环境有关。

## 7. 目录速查

```text
pom.xml                         应用身份、版本和打包配置
src/main/java/com/example/desktop/
  AppLauncher.java              启动参数
  StarterApplication.java       JavaFX 生命周期与更新回执
  pages/                        新工具主要编写的位置
  core/ToolPage.java            业务页面契约
  core/PageContext.java         后台任务、设置、消息等页面服务
  gui/                          窗口、导航、托盘与更新界面
  update/                       下载、校验、安装交接和清理
  db/                           设置存储；可新增业务数据访问类
  utils/                        主题、平台和登录启动等共用能力
src/main/resources/             FXML、CSS、图标
src/main/filtered/              版本、应用身份与安装助手，构建时替换配置
src/build/java/                 仅构建时使用的 JDK 产物工具
.github/workflows/              四平台 CI 与版本发布
```

模板属于可运行的独立起点，后续维护独立于原项目。更新框架时需要同步验证相应代码，不会在新工具中自动拉取或执行原项目源码。
