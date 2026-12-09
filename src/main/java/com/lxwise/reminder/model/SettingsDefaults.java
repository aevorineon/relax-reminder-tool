package com.lxwise.reminder.model;

import java.util.Map;

/** 可调整的办公初始值；只补齐缺失项，不覆盖用户已有选择。 */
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
