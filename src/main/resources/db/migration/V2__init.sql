-- 2.0 独立本地存储；保留已有数据，只在表不存在时创建。
-- settings：k 是唯一设置键（如 sitMinutes），v 是字符串形式的值。
-- 新增设置通常只需在 SettingsDefaults 补键，不需要增加数据库列。
CREATE TABLE IF NOT EXISTS settings (k TEXT PRIMARY KEY, v TEXT NOT NULL);
-- events：真实提醒或手动饮水记录。id 自动分配，time 使用本机 ISO 日期时间文本。
-- type 区分起身活动/喝水补给，status 区分待处理/已完成/已延后/已跳过/中断/手动记录。
-- amount 单位为 ml，seconds 单位为秒。未完成时均为 0，完成后按实际行为更新。
CREATE TABLE IF NOT EXISTS events (
    id INTEGER PRIMARY KEY,
    time TEXT NOT NULL,
    type TEXT NOT NULL,
    status TEXT NOT NULL,
    amount INTEGER NOT NULL,
    seconds INTEGER NOT NULL
);
-- 时间索引帮助保留期清理，避免记录增多后每次删除都扫描整张表。
CREATE INDEX IF NOT EXISTS events_time ON events(time);
