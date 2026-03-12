CREATE TABLE "setting"
(
                           "id" varchar(64),
                           "reminderInterval" int,
                           "relaxInterval" int,
                           "relaxTips" varchar(1024),
                           "hideMode" varchar(32),
                           "promptAudio" bool,
                           "audioAddress" varchar(1024),
                           "selfStart" bool,
                           PRIMARY KEY ("id")
);


CREATE TABLE "reminder_record"
(
    id         varchar(64) primary key,
    method   varchar(32),
    reminderStartTime varchar(64),
    reminderEndTime varchar(64),
    relaxStartTime varchar(64),
    relaxEndTime varchar(64),
    workTime varchar(32),
    relaxTime varchar(32),
    createTime varchar(64)
);

CREATE TRIGGER "limit_reminder_record"
    AFTER INSERT
    ON "reminder_record"
BEGIN
    DELETE FROM "reminder_record"
    WHERE id IN (
        SELECT id FROM "reminder_record"
        ORDER BY createTime DESC
        LIMIT -1 OFFSET 5000 -- 5000 为最大条数
    );
END;

INSERT INTO "setting"("id", "reminderInterval", "relaxInterval", "relaxTips", "hideMode", "promptAudio", "audioAddress", "selfStart") VALUES ('1', 60, 5, '该起身活动一下啦，伸个懒腰、喝点水吧！', 'MODE_COUNTDOWN', 1, NULL, 1);


