package com.lxwise.reminder.model;

import java.util.Map;

/**
 * 设置键名与初始值的唯一清单，布尔值、数字、枚举均按字符串保存到 settings 表。
 * Store 只补齐缺失项，不覆盖用户已有值；设置页的推荐按钮仅回填，保存后才生效。
 * 分钟、毫升、音量百分比的换算在调用处完成；这些默认值允许用户按个人情况调整。
 */
public final class SettingsDefaults {
    private SettingsDefaults() {}

    public static final Map<String, String> VALUES =
            Map.ofEntries(
                    Map.entry("sitEnabled", "true"),
                    Map.entry("sitMinutes", "30"),
                    Map.entry("restMinutes", "3"),
                    Map.entry("waterEnabled", "true"),
                    Map.entry("waterMinutes", "60"),
                    Map.entry("goal", "1200"),
                    Map.entry("cup", "150"),
                    Map.entry("start", "09:00"),
                    Map.entry("end", "18:00"),
                    Map.entry("days", "工作日"),
                    Map.entry("lunch", "true"),
                    Map.entry("fullscreen", "true"),
                    Map.entry("idle", "true"),
                    Map.entry("merge", "true"),
                    Map.entry("mode", "轻量弹窗"),
                    Map.entry("sound", "true"),
                    Map.entry("volume", "40"),
                    Map.entry("startup", "false"),
                    Map.entry("updateCheck", "true"),
                    Map.entry("soundChoice", "晨光钢琴"),
                    Map.entry("soundFile", ""),
                    Map.entry("theme", "A · 清透日常"));
}
