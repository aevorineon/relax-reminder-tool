-- 2.0 独立本地存储；保留已有数据，只在表不存在时创建。
CREATE TABLE IF NOT EXISTS settings (k TEXT PRIMARY KEY, v TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS events (
    id INTEGER PRIMARY KEY,
    time TEXT NOT NULL,
    type TEXT NOT NULL,
    status TEXT NOT NULL,
    amount INTEGER NOT NULL,
    seconds INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS events_time ON events(time);
