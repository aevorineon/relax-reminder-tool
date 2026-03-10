package com.lxwise.reminder.gui;

import java.util.prefs.Preferences;

public class Settings {
    private static final String PREF_INTERVAL = "interval";
    private static final String PREF_MESSAGE = "message";
    private static final String PREF_AUTO_START = "autoStart";

    private Preferences prefs;

    public Settings() {
        prefs = Preferences.userNodeForPackage(Settings.class);
    }

    public int getIntervalMinutes() {
        return prefs.getInt(PREF_INTERVAL, 60);
    }

    public void setIntervalMinutes(int minutes) {
        prefs.putInt(PREF_INTERVAL, minutes);
    }

    public String getReminderMessage() {
        return prefs.get(PREF_MESSAGE, "该站起来活动一下了！");
    }

    public void setReminderMessage(String message) {
        prefs.put(PREF_MESSAGE, message);
    }

    public boolean isAutoStartEnabled() {
        return prefs.getBoolean(PREF_AUTO_START, false);
    }

    public void setAutoStartEnabled(boolean enabled) {
        prefs.putBoolean(PREF_AUTO_START, enabled);
    }
}