package com.lxwise.reminder.model;

import com.lxwise.reminder.client.SettingClient;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

/**
 * @author lstar
 * @create 2026-03
 * @description:
 */
public class SettingProperty {

    public SettingProperty() {

    }
    public static final String DEFAULT_SOUND_FILE = "defaultSound.mp3";

    private String id = "1";

    /**
     * 提醒间隔时间
     */
    private final SimpleIntegerProperty reminderInterval = new SimpleIntegerProperty(60);
    /**
     * 休息间隔时间
     */
    private final SimpleIntegerProperty relaxInterval = new SimpleIntegerProperty(5);

    /**
     * 休息提醒文案
     */
    private final SimpleStringProperty relaxTips = new SimpleStringProperty("该起身活动一下啦，伸个懒腰、喝点水吧！");

    /**
     * 屏蔽设置
     */
    private final SimpleStringProperty hideMode = new SimpleStringProperty("MODE_COUNTDOWN");

    /**
     * 提示音启用
     */
    private final SimpleBooleanProperty promptAudio = new SimpleBooleanProperty(true);

    /**
     * 提示音文件地址
     */
    private final SimpleStringProperty audioAddress = new SimpleStringProperty("");

    /**
     * 开机自启设置
     */
    private final SimpleBooleanProperty selfStart = new SimpleBooleanProperty(true);


    public String getId() {
        return id;
    }

    public int getReminderInterval() {
        return reminderInterval.get();
    }

    public void setReminderInterval(Integer reminderInterval ){
        this.reminderInterval.set(reminderInterval);
    }

    public SimpleIntegerProperty reminderIntervalProperty() {
        return reminderInterval;
    }

    public int getRelaxInterval() {
        return relaxInterval.get();
    }

    public void setRelaxInterval(Integer relaxInterval ){
        this.relaxInterval.set(relaxInterval);
    }

    public SimpleIntegerProperty relaxIntervalProperty() {
        return relaxInterval;
    }

    public String getRelaxTips() {
        return relaxTips.get();
    }

    public void setRelaxTips(String relaxTips ){
        this.relaxTips.set(relaxTips);
    }

    public SimpleStringProperty relaxTipsProperty() {
        return relaxTips;
    }

    public String getHideMode() {
        return hideMode.get();
    }

    public void setHideMode(String hideMode ){
        this.hideMode.set(hideMode);
    }
    public SimpleStringProperty hideModeProperty() {
        return hideMode;
    }

    public boolean getPromptAudio() {
        return promptAudio.get();
    }

    public void setPromptAudio(Boolean promptAudio ){
        this.promptAudio.set(promptAudio);
    }

    public SimpleBooleanProperty promptAudioProperty() {
        return promptAudio;
    }

    public String getAudioAddress() {
        return audioAddress.get();
    }

    public void setAudioAddress(String audioAddress ){
        this.audioAddress.set(audioAddress);
    }

    public SimpleStringProperty audioAddressProperty() {
        return audioAddress;
    }

    public boolean getSelfStart() {
        return selfStart.get();
    }

    public void setSelfStart(Boolean selfStart ){
        this.selfStart.set(selfStart);
    }

    public SimpleBooleanProperty selfStartProperty() {
        return selfStart;
    }


    public void addListener() {
        this.reminderInterval.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.relaxInterval.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.relaxTips.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.hideMode.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.promptAudio.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.audioAddress.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
        this.selfStart.addListener((observable, oldValue, newValue) -> {
            SettingClient.update(this);
        });
    }
}
