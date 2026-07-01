-- 在 Supabase SQL Editor 中执行此文件来创建 work_records 表

CREATE TABLE IF NOT EXISTS work_records (
    id         BIGSERIAL PRIMARY KEY,
    date       DATE NOT NULL,
    summary    TEXT,
    tasks      JSONB DEFAULT '[]',
    problems   JSONB DEFAULT '[]',
    solutions  JSONB DEFAULT '[]',
    keywords   JSONB DEFAULT '[]',
    raw_input  TEXT
);

-- 验证
SELECT * FROM work_records LIMIT 1;
