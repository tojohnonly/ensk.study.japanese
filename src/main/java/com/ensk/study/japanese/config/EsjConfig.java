package com.ensk.study.japanese.config;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class EsjConfig {

    private static final int DEFAULT_ROMAJI_REVEAL_SECONDS = 5;
    private static final int DEFAULT_WORD_FONT_SIZE = 21;
    private static final int DEFAULT_DETAIL_FONT_SIZE = 10;
    private static final int DEFAULT_COUNTDOWN_FONT_SIZE = 8;
    private static final int MAX_FONT_SIZE = 200;
    private static final int DEFAULT_WINDOW_WIDTH = 360;
    private static final int DEFAULT_WINDOW_HEIGHT = 210;
    private static final int MIN_WINDOW_WIDTH = 240;
    private static final int MIN_WINDOW_HEIGHT = 150;
    private static final Color DEFAULT_BACKGROUND_COLOR = new Color(41, 41, 41);
    private static final Color DEFAULT_TEXT_COLOR = Color.WHITE;
    private static final Path DEFAULT_DB_PATH = Path.of("japanese.db").toAbsolutePath().normalize();

    private final Path databasePath;
    private final int displaySeconds;
    private final int romajiRevealSeconds;
    private final boolean alwaysOnTop;
    private final Dimension windowSize;
    private final Integer windowX;
    private final Integer windowY;
    private final float windowOpacity;
    private final int wordFontSize;
    private final int detailFontSize;
    private final int countdownFontSize;
    private final String displayFontFamily;
    private final Color backgroundColor;
    private final Color textColor;

    /**
     * 保存本次运行使用的数据库、窗口属性和显示配置。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param databasePath 数据库绝对路径
     * @param displaySeconds 完整展示时长，单位为秒
     * @param romajiRevealSeconds 罗马字延迟显示时长，单位为秒
     * @param alwaysOnTop 窗口是否始终置顶
     * @param windowSize 已校验的窗口外框尺寸
     * @param windowX 可选的窗口左上角横坐标
     * @param windowY 可选的窗口左上角纵坐标
     * @param windowOpacity 主窗口不透明度
     * @param wordFontSize 单词字号
     * @param detailFontSize 明细字号
     * @param countdownFontSize 倒计时字号
     * @param displayFontFamily 界面字体系列名称
     * @param backgroundColor 主界面背景颜色
     * @param textColor 主界面文字颜色
     */
    private EsjConfig(Path databasePath, int displaySeconds, int romajiRevealSeconds, boolean alwaysOnTop,
                      Dimension windowSize, Integer windowX, Integer windowY, float windowOpacity, int wordFontSize,
                      int detailFontSize, int countdownFontSize, String displayFontFamily, Color backgroundColor, Color textColor) {
        this.databasePath = databasePath;
        this.displaySeconds = displaySeconds;
        this.romajiRevealSeconds = romajiRevealSeconds;
        this.alwaysOnTop = alwaysOnTop;
        this.windowSize = windowSize;
        this.windowX = windowX;
        this.windowY = windowY;
        this.windowOpacity = windowOpacity;
        this.wordFontSize = wordFontSize;
        this.detailFontSize = detailFontSize;
        this.countdownFontSize = countdownFontSize;
        this.displayFontFamily = displayFontFamily;
        this.backgroundColor = backgroundColor;
        this.textColor = textColor;
    }

    /**
     * 从启动目录读取 UTF-8 配置，缺省时使用默认词库、窗口属性、展示时长、罗马字延迟和字体。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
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

        // 缺省和留空均使用默认延迟，零秒允许启动时直接显示罗马字
        String romajiRevealValue = properties.getProperty("display.romaji.reveal.seconds", "").trim();
        int romajiRevealSeconds;
        try {
            romajiRevealSeconds = romajiRevealValue.isEmpty()
                    ? DEFAULT_ROMAJI_REVEAL_SECONDS : Integer.parseInt(romajiRevealValue);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("display.romaji.reveal.seconds 必须是非负整数。", e);
        }
        if (romajiRevealSeconds < 0) {
            throw new IllegalArgumentException("display.romaji.reveal.seconds 必须是非负整数。");
        }

        String alwaysOnTopValue = properties.getProperty("window.always.on.top", "0").trim();
        boolean alwaysOnTop = "1".equals(alwaysOnTopValue);
        if (!alwaysOnTopValue.isEmpty() && !alwaysOnTop && !"0".equals(alwaysOnTopValue)) {
            throw new IllegalArgumentException("window.always.on.top 必须是 0 或 1。");
        }

        // 沿用主窗口原有的最小尺寸，给单词、明细和倒计时留出显示空间
        int windowWidth = EsjConfig.readWindowInteger(properties, "window.width", DEFAULT_WINDOW_WIDTH);
        int windowHeight = EsjConfig.readWindowInteger(properties, "window.height", DEFAULT_WINDOW_HEIGHT);
        if (windowWidth < MIN_WINDOW_WIDTH) {
            throw new IllegalArgumentException("window.width 必须大于等于 " + MIN_WINDOW_WIDTH + "。");
        }
        if (windowHeight < MIN_WINDOW_HEIGHT) {
            throw new IllegalArgumentException("window.height 必须大于等于 " + MIN_WINDOW_HEIGHT + "。");
        }
        Integer windowX = EsjConfig.readWindowInteger(properties, "window.x", null);
        Integer windowY = EsjConfig.readWindowInteger(properties, "window.y", null);
        float windowOpacity = EsjConfig.readWindowOpacity(properties);
        int wordFontSize = EsjConfig.readFontSize(properties, "display.word.font.size", DEFAULT_WORD_FONT_SIZE);
        int detailFontSize = EsjConfig.readFontSize(properties, "display.detail.font.size", DEFAULT_DETAIL_FONT_SIZE);
        int countdownFontSize = EsjConfig.readFontSize(properties, "display.countdown.font.size", DEFAULT_COUNTDOWN_FONT_SIZE);
        String displayFontFamily = properties.getProperty("display.font.family", "Yu Gothic UI").trim();
        if (displayFontFamily.isEmpty()) {
            throw new IllegalArgumentException("display.font.family 不能为空。");
        }
        Color backgroundColor = EsjConfig.readColor(properties, "display.background.color", DEFAULT_BACKGROUND_COLOR);
        Color textColor = EsjConfig.readColor(properties, "display.text.color", DEFAULT_TEXT_COLOR);
        return new EsjConfig(Path.of(databasePath).toAbsolutePath().normalize(), displaySeconds, romajiRevealSeconds, alwaysOnTop,
                new Dimension(windowWidth, windowHeight), windowX, windowY, windowOpacity, wordFontSize,
                detailFontSize, countdownFontSize, displayFontFamily, backgroundColor, textColor);
    }

    /**
     * 读取主窗口不透明度，并限制配置值在 0.0 到 1.0 之间。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param properties 已加载的 UTF-8 配置
     * @return 已校验的主窗口不透明度
     * @throws IllegalArgumentException 配置值不是 0.0 到 1.0 之间的有限数字
     */
    private static float readWindowOpacity(Properties properties) {
        String value = properties.getProperty("window.opacity", "1.0").trim();
        if (value.isEmpty()) {
            return 1.0f;
        }
        double opacity;
        try {
            opacity = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("window.opacity 必须是 0.0 到 1.0 之间的数字。", e);
        }
        if (!Double.isFinite(opacity) || opacity < 0.0 || opacity > 1.0) {
            throw new IllegalArgumentException("window.opacity 必须是 0.0 到 1.0 之间的数字。");
        }
        return (float) opacity;
    }

    /**
     * 读取窗口尺寸或坐标配置，未填写时使用对应的默认值。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param properties 已加载的 UTF-8 配置
     * @param propertyName 窗口配置名称
     * @param defaultValue 未填写时的值，null 表示由窗口计算坐标
     * @return 配置的整数或默认值
     * @throws IllegalArgumentException 配置值不是整数
     */
    private static Integer readWindowInteger(Properties properties, String propertyName, Integer defaultValue) {
        String value = properties.getProperty(propertyName, "").trim();
        if (value.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(propertyName + " 必须是整数。", e);
        }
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
     * 从 RGB 配置读取颜色，并验证三个通道都处于有效范围。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param properties 已加载的 UTF-8 配置
     * @param propertyPrefix RGB 颜色配置的前缀
     * @param defaultColor 未配置时使用的颜色
     * @return 已校验的配置颜色
     * @throws IllegalArgumentException RGB 通道配置不是 0 到 255 之间的整数
     */
    private static Color readColor(Properties properties, String propertyPrefix, Color defaultColor) {
        int red = EsjConfig.readColorChannel(properties, propertyPrefix + ".red", defaultColor.getRed());
        int green = EsjConfig.readColorChannel(properties, propertyPrefix + ".green", defaultColor.getGreen());
        int blue = EsjConfig.readColorChannel(properties, propertyPrefix + ".blue", defaultColor.getBlue());
        return new Color(red, green, blue);
    }

    /**
     * 读取单个 RGB 颜色通道并验证其取值范围。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param properties 已加载的 UTF-8 配置
     * @param propertyName 颜色通道配置名称
     * @param defaultValue 通道默认值
     * @return 0 到 255 之间的颜色通道值
     * @throws IllegalArgumentException 通道配置不是 0 到 255 之间的整数
     */
    private static int readColorChannel(Properties properties, String propertyName, int defaultValue) {
        int channelValue;
        try {
            channelValue = Integer.parseInt(properties.getProperty(propertyName, Integer.toString(defaultValue)).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(propertyName + " 必须是 0 到 255 之间的整数。", e);
        }
        if (channelValue < 0 || channelValue > 255) {
            throw new IllegalArgumentException(propertyName + " 必须是 0 到 255 之间的整数。");
        }
        return channelValue;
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
     * 返回罗马字在当前单词中延迟揭示的配置时长。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     * @return 罗马字延迟时长，单位为秒
     */
    public int getRomajiRevealSeconds() {
        return romajiRevealSeconds;
    }

    /**
     * 判断主窗口是否配置为始终显示在其他窗口前面。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @return 配置为始终置顶时为 true
     */
    public boolean isAlwaysOnTop() {
        return alwaysOnTop;
    }

    /**
     * 返回主窗口的配置外框尺寸。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @return 包含标题栏和边框的窗口尺寸副本
     */
    public Dimension getWindowSize() {
        return new Dimension(windowSize);
    }

    /**
     * 将配置的坐标与屏幕计算出的默认坐标合并。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param defaultX 未设置横坐标时使用的值
     * @param defaultY 未设置纵坐标时使用的值
     * @return 主窗口左上角的启动位置
     */
    public Point getWindowLocation(int defaultX, int defaultY) {
        return new Point(null == windowX ? defaultX : windowX, null == windowY ? defaultY : windowY);
    }

    /**
     * 返回主窗口应用于整个窗口的透明度配置。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @return 0.0 到 1.0 之间的窗口不透明度
     */
    public float getWindowOpacity() {
        return windowOpacity;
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

    /**
     * 返回学习窗口与文字区域使用的配置背景颜色。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 主窗口 RGB 背景颜色
     */
    public Color getBackgroundColor() {
        return backgroundColor;
    }

    /**
     * 返回单词、明细和倒计时的配置文字颜色。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 主窗口 RGB 文字颜色
     */
    public Color getTextColor() {
        return textColor;
    }
}
