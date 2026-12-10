package com.example.desktop.pages;

import com.example.desktop.core.*;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** 默认欢迎页，可直接替换成新工具的业务首页。 */
public final class HomePage implements ToolPage {
    @Override public String title() { return "工作台"; }
    @Override public Node build(PageContext context) {
        Label title = new Label("从你的功能开始"); title.getStyleClass().add("heading");
        Label help = new Label("窗口、双主题、托盘、数据存储和自动更新已经准备好。");
        help.getStyleClass().add("muted");
        Label path = new Label("用户数据目录：" + com.example.desktop.update.AppInfo.dataDirectory());
        path.setWrapText(true);
        VBox card = new VBox(18, title, help, path); card.getStyleClass().add("card");
        return card;
    }
}
