package com.ensk.study.japanese.service;

import com.ensk.study.japanese.config.EsjConfig;
import com.ensk.study.japanese.entity.VocabularyEntry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public class VocabularyRepository implements AutoCloseable {

    private final Connection connection;
    private final Random random = new Random();

    /**
     * 打开 SQLite 词库，仅在新建的默认词库中创建表和初始化演示词汇。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param config 数据库和展示时长配置
     * @throws IOException 数据库目录无法创建
     * @throws SQLException 数据库无法打开或词库结构不正确
     */
    public VocabularyRepository(EsjConfig config) throws IOException, SQLException {
        Path databasePath = config.getDatabasePath();
        Path parentDirectory = databasePath.getParent();
        if (null != parentDirectory) {
            Files.createDirectories(parentDirectory);
        }

        boolean initializeDatabase = config.usesDefaultDatabase() && Files.notExists(databasePath);
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
        try {
            if (initializeDatabase) {
                this.initializeDefaultDatabase();
            } else {
                // 使用用户现有词库，仅校验所需字段，不改写其结构或数据
                this.validateExistingDatabase();
            }
        } catch (SQLException | RuntimeException e) {
            try {
                this.connection.close();
            } catch (SQLException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    /**
     * 为全新默认词库建表并写入可直接学习的初始日语示例。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @throws SQLException 建表或初始化词汇失败
     */
    private void initializeDefaultDatabase() throws SQLException {
        String createTable = "CREATE TABLE vocabulary ("
                + "id INTEGER PRIMARY KEY, "
                + "word TEXT NOT NULL, "
                + "detail TEXT NOT NULL, "
                + "times INTEGER NOT NULL DEFAULT 0 CHECK (times >= 0)"
                + ")";
        String insertWord = "INSERT INTO vocabulary (id, word, detail, times) VALUES (?, ?, ?, ?)";

        // 同一事务中先建表，再预编译数据写入，保证首次启动完整初始化
        connection.setAutoCommit(false);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(createTable);
            try (PreparedStatement insertStatement = connection.prepareStatement(insertWord)) {
                insertExample(insertStatement, 1, "変化", "変化【1】（へんか / henka）：变化、改变。", 7);
                insertExample(insertStatement, 2, "学習", "学習【1】（がくしゅう / gakushuu）：学习。", 0);
                insertExample(insertStatement, 3, "約束", "約束【1】（やくそく / yakusoku）：约定、约束。", 0);
                insertExample(insertStatement, 4, "確認", "確認【1】（かくにん / kakunin）：确认、核实。", 0);
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }
    /**
     * 添加一条默认词库的示例记录。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param statement 预编译插入语句
     * @param id 词汇 ID
     * @param word 日语单词
     * @param detail 单词明细
     * @param times 初始展示次数
     * @throws SQLException 写入词库失败
     */
    private void insertExample(PreparedStatement statement, long id, String word, String detail, long times)
            throws SQLException {
        statement.setLong(1, id);
        statement.setString(2, word);
        statement.setString(3, detail);
        statement.setLong(4, times);
        statement.addBatch();
        statement.executeBatch();
    }

    /**
     * 通过一次无结果查询确认现有数据库包含全部必需字段。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @throws SQLException 缺少词汇表或必要字段
     */
    private void validateExistingDatabase() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeQuery("SELECT id, word, detail, times FROM vocabulary LIMIT 0").close();
        } catch (SQLException e) {
            throw new SQLException(
                    "词库需要包含 vocabulary 表及 id、word、detail、times 四个字段。原有数据库未被修改。", e);
        }
    }

    /**
     * 读取并校验全部词汇，以便在 Java 中按展示次数划分抽词分组。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 按展示次数和 ID 排序的词汇记录
     * @throws SQLException 无法读取词库或存在空值、负数次数等无效记录
     */
    public List<VocabularyEntry> findAll() throws SQLException {
        List<VocabularyEntry> entries = new ArrayList<>();
        String sql = "SELECT id, word, detail, times FROM vocabulary ORDER BY times ASC, id ASC";
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                long id = resultSet.getLong("id");
                String word = resultSet.getString("word");
                String detail = resultSet.getString("detail");
                long times = resultSet.getLong("times");
                boolean timesIsNull = resultSet.wasNull();
                if (null == word || word.trim().isEmpty() || null == detail || timesIsNull || times < 0) {
                    throw new SQLException("词库数据无效。请检查 word、detail 字段以及 times 非空且非负值。");
                }
                entries.add(new VocabularyEntry(id, word, detail, times));
            }
        }
        return entries;
    }

    /**
     * 完整展示当前词后，在 SQLite 中原子增加其展示次数。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param entry 完整展示的词汇
     * @return 已更新次数的词汇副本
     * @throws SQLException 词汇不存在或次数更新失败
     */
    public VocabularyEntry incrementTimes(VocabularyEntry entry) throws SQLException {
        String sql = "UPDATE vocabulary SET times = times + 1 WHERE id = ? AND times < 9223372036854775807";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, entry.getId());
            if (1 != statement.executeUpdate()) {
                throw new SQLException("词汇次数未能更新，应用已停止自动轮播。");
            }
        }
        return entry.withIncrementedTimes();
    }

    /**
     * 按展示次数将词汇划分为尽可能对半的低次数组和高次数组。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param entries 完整词库
     * @return 最多包含两个且次数互不相同的均衡词汇组
     */
    private List<List<VocabularyEntry>> splitByTimes(List<VocabularyEntry> entries) {
        List<List<VocabularyEntry>> groups = new ArrayList<>(2);
        if (entries.isEmpty()) {
            return groups;
        }
        if (entries.stream().allMatch(entry -> entry.getTimes() == entries.get(0).getTimes())) {
            groups.add(new ArrayList<>(entries));
            return groups;
        }

        int bestSplit = 1;
        int bestDifference = Math.abs(entries.size() - 2);
        for (int split = 1; split < entries.size(); split++) {
            if (entries.get(split - 1).getTimes() == entries.get(split).getTimes()) {
                continue;
            }
            int difference = Math.abs(entries.size() - 2 * split);
            if (difference < bestDifference) {
                bestDifference = difference;
                bestSplit = split;
            }
        }
        groups.add(new ArrayList<>(entries.subList(0, bestSplit)));
        groups.add(new ArrayList<>(entries.subList(bestSplit, entries.size())));
        return groups;
    }

    /**
     * 按 70% 低次数、30% 高次数的比例抽词，并排除当前展示词。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param entries 按次数升序排列的完整词库
     * @param currentId 当前词 ID
     * @return 根据学习频率抽取的新词
     * @throws SQLException 词库没有可展示词汇
     */
    public VocabularyEntry pickNext(List<VocabularyEntry> entries, Long currentId) throws SQLException {
        if (entries.isEmpty()) {
            throw new SQLException("词库中没有可展示的有效单词。");
        }

        List<List<VocabularyEntry>> groups = this.splitByTimes(entries);
        List<VocabularyEntry> selectedGroup = groups.size() == 1 || random.nextInt(100) < 70
                ? groups.get(0)
                : groups.get(1);
        List<VocabularyEntry> candidates = selectedGroup.stream()
                .filter(entry -> !Objects.equals(entry.getId(), currentId))
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);

        // 所选次数组只有当前词时回退到另一组，避免连续显示同一条记录
        if (candidates.isEmpty()) {
            candidates = groups.stream()
                    .flatMap(List::stream)
                    .filter(entry -> !Objects.equals(entry.getId(), currentId))
                    .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
        }
        if (candidates.isEmpty()) {
            candidates = entries;
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * 释放打开的 SQLite 连接。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @throws SQLException 无法关闭数据库连接
     */
    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
