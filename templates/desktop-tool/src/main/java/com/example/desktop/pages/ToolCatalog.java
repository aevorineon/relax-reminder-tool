package com.example.desktop.pages;

import com.example.desktop.core.ToolPage;
import java.util.List;

/** 新功能的唯一注册入口。添加一个实现 ToolPage 的类，再加入这个列表即可。 */
public final class ToolCatalog {
    private ToolCatalog() {}
    public static List<ToolPage> pages() { return List.of(new HomePage(), new ExamplePage()); }
}
