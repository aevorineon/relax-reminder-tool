package com.lxwise.reminder.gui;

import com.lxwise.reminder.model.ProjectInfoModel;
import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.StateStore;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.ResourceBundle;

/**
 * @author lstar
 * @create 2025-03
 * @description: 关于我
 */
public class AboutMeController {
    private static Logger logger = LoggerFactory.getLogger(AboutMeController.class);

    @FXML private ImageView avatarImageView;
    @FXML private Label nameLabel;
    @FXML private Label titleLabel;
    @FXML private Hyperlink githubLink;
    @FXML private Hyperlink giteeLink;
    @FXML private Hyperlink csdnLink;
    @FXML private Hyperlink qqLink;
    @FXML public Hyperlink emailLink;
    @FXML public Hyperlink wechatLink;
    @FXML private VBox projectListBox;
    @FXML
    public void initialize() {
        nameLabel.setText("lxwise");
        titleLabel.setText("全栈开发者 / Java & Vue爱好者 / Javafx开源社区贡献者");
        titleLabel.setTooltip(new Tooltip("全栈开发者 / Java & Vue爱好者 / Javafx开源社区贡献者"));

        avatarImageView.setImage(new Image("/images/author.jpg", true));
        avatarImageView.setClip(createCircularClip());

        githubLink.setOnAction(e -> openUrl("https://github.com/lxwise"));
        giteeLink.setOnAction(e -> openUrl("https://gitee.com/lxwise"));
        csdnLink.setOnAction(e -> openUrl("https://blog.csdn.net/qq_41940721"));
        qqLink.setOnAction(e -> copyAndMsg("1444073716"));
        wechatLink.setOnAction(e -> copyAndMsg("1444073716"));
        emailLink.setOnAction(e -> copyAndMsg("1444073716@qq.com"));

        Tooltip tip = new Tooltip("点击跳转");
        githubLink.setTooltip(tip); giteeLink.setTooltip(tip); csdnLink.setTooltip(tip);
        String copyStr = "点击复制";
        qqLink.setTooltip(new Tooltip(copyStr));
        wechatLink.setTooltip(new Tooltip(copyStr));
        emailLink.setTooltip(new Tooltip(copyStr));

        initProjects();
    }

    private void initProjects() {
        List<ProjectInfoModel> projects = List.of(
                new ProjectInfoModel("\uD83D\uDCD6 iris-blog", "https://gitee.com/lxwise/iris-blog_parent",
                       "鸢尾博客系统，基于Spring Boot+Vue3+TypeScript+Vite+JavaFx，支持移动端自适应，配有完备的前台和后台管理功能。后端使用Sa-Token进行权限管理，支持动态菜单权限、服务健康监控、数据流量统计，支持QQ、微博、码云、GitHub等三方登录。"),
                new ProjectInfoModel("\uD83D\uDCE4 fx-updater", "https://gitee.com/lxwise/fx-updater",
                        "JavaFx自动更新启动器，提供了一个一体化的方案来解决基于JavaFX框架并打包为独立桌面应用程序的应用的更新升级问题。"),
                new ProjectInfoModel("\uD83D\uDCE1 elastic-desktop-manager", "https://gitee.com/lxwise/elastic-desktop-manager",
                        "ES 数据可视化工具，elastic-desktop-manager是一款JavaFX写的elasticsearch查询管理工具。支持图形化界面构建复杂查询条件的简单查询,聚合查询,支持RESTAPI和SQL语句查询，支持ES的状态，性能，索引查询。"),
                new ProjectInfoModel("🔧 jfx-maven-plugin", "https://gitee.com/lxwise/jfx-maven-plugin",
                        "Javafx打包插件，jfx-maven-plugin是一个基于Jpackage编写的打包插件。支持模块化和非模块化。支持一键打包全平台（Windows, Mac, Linux）可执行文件（app-image, exe, msi, rpm, deb, pkg, dmg）。")
        );

        for (ProjectInfoModel p : projects) {
            // 标题文本
            Label linkLabel = new Label(p.getName());
            linkLabel.getStyleClass().add("project-title");

            // 描述文本
            Label desc = new Label(p.getDesc());
            desc.getStyleClass().add("project-desc");
            desc.setWrapText(true);

            // 整个 VBox 卡片
            VBox projectBox = new VBox(5, linkLabel, desc);
            projectBox.getStyleClass().add("project-box");

            // 设置点击跳转
            projectBox.setOnMouseClicked(e -> openUrl(p.getUrl()));
            Tooltip.install(projectBox, new Tooltip("点击跳转"));
            projectBox.setCursor(Cursor.HAND); // 鼠标悬浮变手形

            projectListBox.getChildren().add(projectBox);
        }
    }

    private void openUrl(String url) {
        try {
            StateStore.hostServices.showDocument(url);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    private void copyAndMsg(String text) {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        clipboard.setContent(content);

        MessageUtils.success("已复制到剪切板");

    }

    private Circle createCircularClip() {
        Circle clip = new Circle(50, 50, 50);
        return clip;
    }
}
