package com.example.desktop.core;

import javafx.scene.Node;

/** 一个业务页面的最小契约。只描述名称和页面内容，导航、主题和生命周期交给框架。 */
public interface ToolPage {
    String title();
    Node build(PageContext context);
}
