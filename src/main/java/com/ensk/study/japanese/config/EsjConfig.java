package com.ensk.study.japanese.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class EsjConfig {

    private static final int DEFAULT_WORD_FONT_SIZE = 21;
    private static final int DEFAULT_DETAIL_FONT_SIZE = 10;
    private static final int DEFAULT_COUNTDOWN_FONT_SIZE = 8;
    private static final int MAX_FONT_SIZE = 200;
    private static final Path DEFAULT_DB_PATH = Path.of("japanese.db").toAbsolutePath().normalize();

    private final Path databasePath;
    private final int displaySeconds;
    private final int wordFontSize;
    private final int detailFontSize;
    private final int countdownFontSize;
    private final String displayFontFamily;

    /**
     * 保存本次运行使用的数据库路径和展示时长。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param databasePath 数据库绝对路径
     * @param displaySeconds 完整展示时长，单位为秒
     * @param wordFontSize 单词字号
     * @param detailFontSize 明细字号
     * @param countdownFontSize 倒计时字号
     * @param displayFontFamily 界面字体系列名称
     */
    private EsjConfig(Path databasePath, int displaySeconds, int wordFontSize, int detailFontSize,
                      int countdownFontSize, String displayFontFamily) {
        this.databasePath = databasePath;
        this.displaySeconds = displaySeconds;
        this.wordFontSize = wordFontSize;
        this.detailFontSize = detailFontSize;
        this.countdownFontSize = countdownFontSize;
        this.displayFontFamily = displayFontFamily;
    }

    /**
     * 从启动目录读取 UTF-8 配置，缺省时使用默认词库、展示时长和字体。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 当前运行配置
     * @throws IOException 配置文件无法读取
     * @throws IllegalArgumentException 配置值无效
     */
    public static EsjConfig load() throws IOException {
        Properties properties = new Properties();
        Path configPath = Path.of("esj.conf");
        if (!Files.notExists(configPath)) {
            try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }

        // 解析配置路径并校验展示时长，避免无效值进入轮播计时
        String databasePath = properties.getProperty("db.path", DEFAULT_DB_PATH.toString()).trim();
        if (databasePath.isEmpty()) {
            throw new IllegalArgumentException("db.path 不能为空。");
        }

        int displaySeconds;
        try {
            displaySeconds = Integer.parseInt(properties.getProperty("display.seconds", "15").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("display.seconds 必须是正整数。", e);
        }
        if (displaySeconds <= 0) {
            throw new IllegalArgumentException("display.seconds 必须是正整数。");
        }
        int wordFontSize = EsjConfig.readFontSize(properties, "display.word.font.size", DEFAULT_WORD_FONT_SIZE);
        int detailFontSize = EsjConfig.readFontSize(properties, "display.detail.font.size", DEFAULT_DETAIL_FONT_SIZE);
        int countdownFontSize = EsjConfig.readFontSize(properties, "display.countdown.font.size", DEFAULT_COUNTDOWN_FONT_SIZE);
        String displayFontFamily = properties.getProperty("display.font.family", "Yu Gothic UI").trim();
        if (displayFontFamily.isEmpty()) {
            throw new IllegalArgumentException("display.font.family 不能为空。");
        }
        return new EsjConfig(Path.of(databasePath).toAbsolutePath().normalize(), displaySeconds,
                wordFontSize, detailFontSize, countdownFontSize, displayFontFamily);
    }

    /**
     * 读取并校验界面字号，限制字号为 1 到 200。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param properties 已加载的 UTF-8 配置
     * @param propertyName 字号配置名称
     * @param defaultSize 未设置时使用的默认字号
     * @return 已验证的字体大小
     * @throws IllegalArgumentException 配置的字号不是 1 到 200 之间的整数
     */
    private static int readFontSize(Properties properties, String propertyName, int defaultSize) {
        int fontSize;
        try {
            fontSize = Integer.parseInt(properties.getProperty(propertyName, Integer.toString(defaultSize)).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(propertyName + " 必须是 1 到 " + MAX_FONT_SIZE + " 之间的整数。", e);
        }
        if (fontSize < 1 || fontSize > MAX_FONT_SIZE) {
            throw new IllegalArgumentException(propertyName + " 必须是 1 到 " + MAX_FONT_SIZE + " 之间的整数。");
        }
        return fontSize;
    }

    /**
     * 返回要打开的词库路径。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 数据库绝对路径
     */
    public Path getDatabasePath() {
        return databasePath;
    }

    /**
     * 判断是否使用可自动初始化的默认词库。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 使用默认词库时为 true
     */
    public boolean usesDefaultDatabase() {
        return DEFAULT_DB_PATH.equals(databasePath);
    }

    /**
     * 返回每次展示需要走完的时长。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 展示时长，单位为秒
     */
    public int getDisplaySeconds() {
        return displaySeconds;
    }

    /**
     * 返回日语单词的基础字号。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 日语单词字号
     */
    public int getWordFontSize() {
        return wordFontSize;
    }

    /**
     * 返回词汇解释的基础字号。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 词汇明细字号
     */
    public int getDetailFontSize() {
        return detailFontSize;
    }

    /**
     * 返回右下角倒计时的基础字号。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 倒计时字号
     */
    public int getCountdownFontSize() {
        return countdownFontSize;
    }

    /**
     * 返回应用窗口显示文字使用的字体系列。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 界面字体系列名称
     */
    public String getDisplayFontFamily() {
        return displayFontFamily;
    }
}
