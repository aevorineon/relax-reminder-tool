package com.lxwise.reminder.client;

import com.lxwise.reminder.model.SettingProperty;
import com.lxwise.reminder.utils.DatasourceUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @author lstar
 * @create 2025-02
 * @description: 应用设置sql
 */
public class SettingClient {
    private final static String INSERT = "insert into setting(id,reminderInterval,relaxInterval,relaxTips,hideMode,promptAudio,audioAddress,selfStart) values ('1','%d','%d',%s,%s,%b,'%s','%b')";
    private final static String UPDATE = "update setting set reminderInterval='%d',relaxInterval='%d',relaxTips=%s,hideMode=%s,promptAudio=%b,audioAddress='%s',selfStart='%b' where id='1'";
    private final static Logger logger = LoggerFactory.getLogger(SettingClient.class);

    private static SettingProperty INSTANCE = null;

    static {
        SettingProperty property = DatasourceUtils.query4Object("select * from setting where id='1'", SettingProperty.class);
        if (property == null) {
            property = new SettingProperty();
            DatasourceUtils.execute(String.format(INSERT, property.getReminderInterval(), property.getRelaxInterval(), property.getRelaxTips(), property.getHideMode(), property.getPromptAudio(), property.getAudioAddress(), property.getSelfStart()));
        }
        INSTANCE = property;
    }

    /**
     * 写
     *
     * @param property 设置
     */
    public static void update(SettingProperty property) {
        DatasourceUtils.execute(String.format(UPDATE,property.getReminderInterval(), property.getRelaxInterval(), property.getRelaxTips(), property.getHideMode(), property.getPromptAudio(), property.getAudioAddress(), property.getSelfStart()));
        logger.info("更新配置:{}", property);
    }

    public static SettingProperty get() {
        return INSTANCE;
    }
}
