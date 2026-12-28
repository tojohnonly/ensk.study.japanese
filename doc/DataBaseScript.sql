-- 为新建日语词库执行以下 SQLite 脚本。
-- 已存在 vocabulary 表的词库请勿重复执行。

CREATE TABLE vocabulary (
    id INTEGER PRIMARY KEY,
    word TEXT NOT NULL,
    detail TEXT NOT NULL,
    times INTEGER NOT NULL DEFAULT 0 CHECK (times >= 0)
);

INSERT INTO vocabulary (id, word, detail, times) VALUES
    (1, '変化', '変化【1】（へんか / henka）：变化、改变。', 7),
    (2, '学習', '学習【1】（がくしゅう / gakushuu）：学习。', 0),
    (3, '約束', '約束【1】（やくそく / yakusoku）：约定、约束。', 0),
    (4, '確認', '確認【1】（かくにん / kakunin）：确认、核实。', 0);
