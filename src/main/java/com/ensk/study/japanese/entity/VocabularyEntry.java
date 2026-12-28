package com.ensk.study.japanese.entity;

public class VocabularyEntry {

    private final long id;
    private final String word;
    private final String detail;
    private final long times;

    /**
     * 保存数据库中一条词汇记录的标识、显示内容和学习次数。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param id 词汇 ID
     * @param word 日语单词
     * @param detail 单词明细
     * @param times 已完整显示次数
     */
    public VocabularyEntry(long id, String word, String detail, long times) {
        this.id = id;
        this.word = word;
        this.detail = detail;
        this.times = times;
    }

    /**
     * 返回词汇的数据库 ID。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 词汇 ID
     */
    public long getId() {
        return id;
    }

    /**
     * 返回要居中显示的日语单词。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 日语单词
     */
    public String getWord() {
        return word;
    }

    /**
     * 返回原样显示的日语词汇明细。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 词汇明细
     */
    public String getDetail() {
        return detail;
    }

    /**
     * 返回该词汇成功完成的展示次数。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 完整显示次数
     */
    public long getTimes() {
        return times;
    }

    /**
     * 创建与数据库自增次数相符的新记录副本。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 更新展示次数后的词汇记录
     */
    public VocabularyEntry withIncrementedTimes() {
        return new VocabularyEntry(id, word, detail, times + 1);
    }
}
