package com.lxwise.reminder.client;

import com.lxwise.reminder.model.SettingProperty;
import com.lxwise.reminder.utils.DatasourceUtils;
import com.lxwise.reminder.utils.Debounce;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * @author lstar
 * @create 2025-02
 * @description: 应用设置sql
 */
public class SettingClient {
    // 使用 ? 占位符，改为预编译语句
    private final static String INSERT = "INSERT INTO setting(id, reminderInterval, relaxInterval, relaxTips, hideMode, promptAudio, audioAddress, selfStart,activeStartTime,activeEndTime) VALUES (?, ?, ?, ?, ?, ?, ?, ?,?,?)";
    private final static String UPDATE = "UPDATE setting SET reminderInterval=?, relaxInterval=?, relaxTips=?, hideMode=?, promptAudio=?, audioAddress=?, selfStart=?, activeStartTime=?, activeEndTime=? WHERE id='1'";
    private final static Logger logger = LoggerFactory.getLogger(SettingClient.class);
    private final static Debounce DEBOUNCE = new Debounce(Duration.ofMillis(100));
    private static SettingProperty INSTANCE = null;

    static {
        SettingProperty property = DatasourceUtils.query4Object("SELECT * FROM setting WHERE id='1'", SettingProperty.class);
        if (property == null) {
            property = new SettingProperty();
            // 使用预编译插入
            DatasourceUtils.execute(INSERT,
                    "1",
                    property.getReminderInterval(),
                    property.getRelaxInterval(),
                    property.getRelaxTips(),
                    property.getHideMode(),
                    property.getPromptAudio(),
                    property.getAudioAddress(),
                    property.getSelfStart(),
                    property.getActiveStartTime(),
                    property.getActiveEndTime()
            );
        }
        INSTANCE = property;
        INSTANCE.addListener();
    }

    public static Debounce debounce() {
        return DEBOUNCE;
    }

    /**
     * 写
     *
     * @param property 设置
     */
    public static void update(SettingProperty property) {
        DEBOUNCE.execute(() -> {
            // 使用预编译更新
            DatasourceUtils.execute(UPDATE,
                    property.getReminderInterval(),
                    property.getRelaxInterval(),
                    property.getRelaxTips(),
                    property.getHideMode(),
                    property.getPromptAudio(),
                    property.getAudioAddress(),
                    property.getSelfStart(),
                    property.getActiveStartTime(),
                    property.getActiveEndTime()
            );
            logger.info("更新配置:{}", property);
        });
    }

    public static SettingProperty get() {
        return INSTANCE;
    }
}