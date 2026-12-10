package com.example.desktop.pages;

import com.example.desktop.core.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.*;

/** FXML 与业务代码分开：演示真实设置持久化和后台任务，可替换为自己的功能。 */
public final class ExamplePage implements ToolPage {
    @FXML private Label result;
    @FXML private Button run;

    @Override public String title() { return "功能示例"; }

    @Override public Node build(PageContext context) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/desktop/pages/ExamplePage.fxml"));
        loader.setController(this);
        Node content;
        try { content = loader.load(); }
        catch (java.io.IOException error) { throw new IllegalStateException("无法加载示例页面", error); }
        int previous;
        try { previous = Integer.parseInt(context.preferences().get("example.count", "0")); }
        catch (NumberFormatException invalid) { previous = 0; }
        int[] count = {previous};
        result.setText("已执行 " + count[0] + " 次");
        run.setOnAction(event -> {
            run.setDisable(true);
            context.background(() -> {
                // 在这里调用耗时的扫描、文件处理或网络功能，不直接操作 JavaFX 控件。
                Thread.sleep(400);
                return "任务完成";
            }, message -> {
                context.preferences().put("example.count", String.valueOf(++count[0]));
                result.setText(message + " · 已执行 " + count[0] + " 次"); run.setDisable(false);
            });
        });
        return content;
    }
}
