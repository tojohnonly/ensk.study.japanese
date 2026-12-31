package com.ensk.study.japanese.ui;

import com.ensk.study.japanese.config.EsjConfig;
import com.ensk.study.japanese.entity.VocabularyEntry;
import com.ensk.study.japanese.service.VocabularyRepository;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.dnd.DragSource;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StudyWindow extends JDialog {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final int TIMER_TICK_MILLISECONDS = 100;
    private static final Color BACKGROUND_COLOR = new Color(41, 41, 41);
    private static final Color FOREGROUND_COLOR = Color.WHITE;
    private static final Pattern FIRST_PARENTHESIS = Pattern.compile("^[^()（）]*(?:\\(([^()（）\\r\\n]*)\\)|（([^()（）\\r\\n]*)）)");
    private static final Pattern KANA_AND_ROMAJI = Pattern.compile(
            "[\\p{IsHiragana}\\p{IsKatakana}][\\p{IsHiragana}\\p{IsKatakana}ーｰ゛゜ﾞﾟ\\p{M}]*\\h*[/／]\\h*"
                    + "(\\p{IsLatin}[\\p{IsLatin}\\p{M}]*(?:[’' -]\\p{IsLatin}[\\p{IsLatin}\\p{M}]*)*)"
                    + "(?=\\h*(?:[,，、;；]|$))");

    private final VocabularyRepository repository;
    private final EsjConfig config;
    private final int displaySeconds;
    private final long romajiRevealRemainingNanos;
    private final JPanel contentPanel = new JPanel(new GridBagLayout());
    private final JPanel footerPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
    private final JPanel vocabularyPanel = new JPanel();
    private final List<StudyVisit> history = new ArrayList<>();
    private final SystemTrayController systemTrayController;
    private final JLabel wordLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel detailLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel errorLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel countdownLabel = new JLabel("", SwingConstants.RIGHT);
    private final Timer timer;

    private StudyVisit currentVisit;
    private int historyIndex;
    private long deadlineNanos;
    private boolean paused;
    private boolean minimized;
    private boolean closed;
    private boolean persistenceFailed;
    private String maskedDetail;
    private String displayError = "";

    /**
     * 创建固定尺寸的学习对话框，安装通知区域图标，并准备首轮计时和明细。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     * @param repository 已打开且经过校验的 SQLite 词库
     * @param config 已校验的窗口和显示配置
     * @param firstEntry 第一个显示的词汇
     * @throws IOException 当前目录的应用图标缺失或无法解码
     */
    public StudyWindow(VocabularyRepository repository, EsjConfig config, VocabularyEntry firstEntry) throws IOException {
        super(StudyWindow.createHiddenOwner(), "Ensk's Japanese", Dialog.ModalityType.MODELESS);
        this.repository = repository;
        this.config = config;
        this.displaySeconds = config.getDisplaySeconds();
        // 将揭示延迟换算为倒计时阈值，至少保留最后一秒显示罗马字
        int romajiRevealSeconds = Math.min(config.getRomajiRevealSeconds(), displaySeconds - 1);
        this.romajiRevealRemainingNanos = (displaySeconds - romajiRevealSeconds) * NANOS_PER_SECOND;
        Image applicationIcon = StudyWindow.loadApplicationIcon();
        this.setIconImage(applicationIcon);
        this.setAlwaysOnTop(config.isAlwaysOnTop());
        this.history.add(new StudyVisit(firstEntry, displaySeconds));
        this.currentVisit = history.get(0);
        this.timer = new Timer(TIMER_TICK_MILLISECONDS, event -> this.updateCountdown());

        this.createContent();
        this.registerKeyboardShortcuts();
        this.registerPauseClickListeners(this.getRootPane());
        this.addComponentListener(new ComponentAdapter() {
            /**
             * 窗口尺寸改变时更新日语明细的最大换行宽度。
             * <p>
             *
             * @author Codex
             * @date 2026/12/28
             * @version 1.0.0
             * @param event 窗口尺寸事件
             */
            @Override
            public void componentResized(ComponentEvent event) {
                StudyWindow.this.refreshDetailWrapping();
            }

            /**
             * 窗口首次显示或从托盘恢复时，重新排版并启动可见时间的倒计时。
             * <p>
             *
             * @author Codex
             * @date 2026/12/31
             * @version 1.0.0
             * @param event 窗口显示事件
             */
            @Override
            public void componentShown(ComponentEvent event) {
                StudyWindow.this.refreshDetailWrapping();
                StudyWindow.this.startCurrentVisit();
            }
        });
        this.addWindowListener(new WindowAdapter() {
            /**
             * 将标题栏关闭操作转换为隐藏到通知区域，并冻结当前倒计时。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param event 窗口关闭事件
             */
            @Override
            public void windowClosing(WindowEvent event) {
                StudyWindow.this.hideToTray();
            }
        });

        this.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        this.setResizable(false);
        this.setSize(config.getWindowSize());
        this.positionWindow();
        if (config.getWindowOpacity() < 1.0f) {
            // 设置透明度前先创建原生窗口句柄，供 Windows 分层窗口接口使用
            this.addNotify();
            WindowsWindowOpacity.apply(this, config.getWindowOpacity());
        }
        this.refreshPresentation();
        try {
            this.systemTrayController = new SystemTrayController(this, config, applicationIcon);
        } catch (java.awt.AWTException e) {
            this.dispose();
            this.getOwner().dispose();
            throw new IllegalStateException("无法创建日语学习通知区域图标。", e);
        }
    }

    /**
     * 创建不会显示在任务栏中的隐形对话框所有者。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @return 未显示的原生窗口所有者
     */
    private static JFrame createHiddenOwner() {
        return new JFrame();
    }

    /**
     * 读取当前启动目录的 app.ico，供学习对话框和通知区域使用。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @return Windows 桌面窗口和通知区域使用的应用图标
     * @throws IOException 图标不存在、ICO 目录无效或图像无法解码
     */
    private static Image loadApplicationIcon() throws IOException {
        Path iconPath = Path.of("app.ico");
        if (Files.notExists(iconPath)) {
            throw new IOException("未找到应用图标：" + iconPath.toAbsolutePath());
        }
        byte[] iconBytes = Files.readAllBytes(iconPath);
        if (iconBytes.length < 22) {
            throw new IOException("应用图标不是有效的 ICO 文件：" + iconPath.toAbsolutePath());
        }

        ByteBuffer directory = ByteBuffer.wrap(iconBytes).order(ByteOrder.LITTLE_ENDIAN);
        int imageCount = Short.toUnsignedInt(directory.getShort(4));
        if (Short.toUnsignedInt(directory.getShort(0)) != 0 || Short.toUnsignedInt(directory.getShort(2)) != 1
                || imageCount == 0 || 6L + imageCount * 16L > iconBytes.length) {
            throw new IOException("应用图标的 ICO 目录无效：" + iconPath.toAbsolutePath());
        }

        int bestImageEntry = 6;
        int bestImageArea = 0;
        for (int entryIndex = 0; entryIndex < imageCount; entryIndex++) {
            int entryOffset = 6 + entryIndex * 16;
            int width = Byte.toUnsignedInt(iconBytes[entryOffset]);
            int height = Byte.toUnsignedInt(iconBytes[entryOffset + 1]);
            int imageArea = (width == 0 ? 256 : width) * (height == 0 ? 256 : height);
            if (imageArea > bestImageArea) {
                bestImageArea = imageArea;
                bestImageEntry = entryOffset;
            }
        }

        long imageLength = Integer.toUnsignedLong(directory.getInt(bestImageEntry + 8));
        long imageOffset = Integer.toUnsignedLong(directory.getInt(bestImageEntry + 12));
        if (imageLength == 0 || imageOffset + imageLength > iconBytes.length || imageLength > Integer.MAX_VALUE
                || imageOffset > Integer.MAX_VALUE) {
            throw new IOException("应用图标的 ICO 图像数据无效：" + iconPath.toAbsolutePath());
        }
        Image image = ImageIO.read(new ByteArrayInputStream(iconBytes, (int) imageOffset, (int) imageLength));
        if (null == image) {
            throw new IOException("无法解码应用图标：" + iconPath.toAbsolutePath());
        }
        return image;
    }

    /**
     * 创建独立的故障提示窗口，显示配置或 SQLite 启动失败原因。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param message 配置、数据库或词库错误的描述
     */
    public static void showStartupError(String message) {
        StudyWindow.showStartupError(message, "Yu Gothic UI");
    }

    /**
     * 显示应用启动错误，并使用当前选定的界面字体。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param message 错误窗口需要显示的内容
     * @param displayFontFamily 已配置的界面字体系列名称
     */
    public static void showStartupError(String message, String displayFontFamily) {
        JFrame errorWindow = new JFrame("Ensk's Japanese");
        errorWindow.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        errorWindow.setLayout(new BorderLayout());
        errorWindow.getContentPane().setBackground(BACKGROUND_COLOR);

        JLabel errorLabel = new JLabel(
                "<html><div style='text-align:center;width:420px'>"
                        + StudyWindow.escapeHtml(message)
                        + "</div></html>",
                SwingConstants.CENTER);
        errorLabel.setForeground(FOREGROUND_COLOR);
        String fontFamily = null == displayFontFamily || displayFontFamily.isBlank()
                ? "Yu Gothic UI"
                : displayFontFamily;
        errorLabel.setFont(new Font(fontFamily, Font.PLAIN, 16));
        errorLabel.setBorder(BorderFactory.createEmptyBorder(32, 24, 32, 24));
        errorWindow.add(errorLabel, BorderLayout.CENTER);
        errorWindow.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "closeStartupError");
        errorWindow.getRootPane().getActionMap().put("closeStartupError", new AbstractAction() {
            /**
             * 使用 ESC 关闭不能启动学习的错误提示窗口。
             * <p>
             *
             * @author Codex
             * @date 2026/12/28
             * @version 1.0.0
             * @param event 按键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                errorWindow.dispose();
            }
        });
        errorWindow.setMinimumSize(new Dimension(480, 190));
        errorWindow.pack();
        errorWindow.setLocationRelativeTo(null);
        errorWindow.setVisible(true);
    }

    /**
     * 按词汇软件的深灰风格组装正中央的词汇和右下角倒计时。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void createContent() {
        JPanel content = this.contentPanel;
        content.setOpaque(true);
        content.setBackground(this.config.getBackgroundColor());
        content.setBorder(BorderFactory.createEmptyBorder(28, 32, 14, 32));

        JPanel vocabulary = this.vocabularyPanel;
        vocabulary.setLayout(new BoxLayout(vocabulary, BoxLayout.Y_AXIS));
        vocabulary.setOpaque(false);

        wordLabel.setAlignmentX(CENTER_ALIGNMENT);
        wordLabel.setForeground(this.config.getTextColor());
        wordLabel.setFont(new Font(config.getDisplayFontFamily(), Font.PLAIN, config.getWordFontSize()));

        detailLabel.setAlignmentX(CENTER_ALIGNMENT);
        detailLabel.setForeground(this.config.getTextColor());
        detailLabel.setFont(new Font(config.getDisplayFontFamily(), Font.PLAIN, config.getDetailFontSize()));
        detailLabel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        errorLabel.setAlignmentX(CENTER_ALIGNMENT);
        errorLabel.setForeground(this.config.getTextColor());
        errorLabel.setFont(new Font(config.getDisplayFontFamily(), Font.PLAIN, config.getDetailFontSize()));
        errorLabel.setBorder(BorderFactory.createEmptyBorder(6, 4, 0, 4));
        errorLabel.setVisible(false);

        vocabulary.add(wordLabel);
        vocabulary.add(detailLabel);
        vocabulary.add(errorLabel);

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.weighty = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        content.add(vocabulary, constraints);

        JPanel footer = this.footerPanel;
        footer.setOpaque(true);
        footer.setBackground(this.config.getBackgroundColor());
        footer.setBorder(BorderFactory.createEmptyBorder(0, 6, 5, 8));

        countdownLabel.setForeground(this.config.getTextColor());
        countdownLabel.setFont(new Font(config.getDisplayFontFamily(), Font.PLAIN, config.getCountdownFontSize()));
        footer.add(countdownLabel);
        footer.add(Box.createHorizontalStrut(2));

        this.setLayout(new BorderLayout());
        this.add(content, BorderLayout.CENTER);
        this.add(footer, BorderLayout.SOUTH);
    }

    /**
     * 注册学习窗口获得焦点时可用的暂停、全角空格、隐藏到通知区域和历史导航快捷键。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    private void registerKeyboardShortcuts() {
        InputMap inputMap = this.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        inputMap.put(KeyStroke.getKeyStroke("SPACE"), "toggleStudyPause");
        // 日文输入法可能把空格提交为全角空格字符，将两种空格都映射到暂停动作
        inputMap.put(KeyStroke.getKeyStroke('\u3000'), "toggleStudyPause");
        inputMap.put(KeyStroke.getKeyStroke("ESCAPE"), "hideToTray");
        inputMap.put(KeyStroke.getKeyStroke("LEFT"), "previousWord");
        inputMap.put(KeyStroke.getKeyStroke("RIGHT"), "nextWord");

        this.getRootPane().getActionMap().put("toggleStudyPause", new AbstractAction() {
            /**
             * 切换当前词汇的暂停状态，不记录尚未完成的展示。
             * <p>
             *
             * @author Codex
             * @date 2026/12/28
             * @version 1.0.0
             * @param event 快捷键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                StudyWindow.this.togglePause();
            }
        });
        this.getRootPane().getActionMap().put("hideToTray", new AbstractAction() {
            /**
             * 按 Esc 时隐藏学习窗口，保留当前词汇和剩余时间。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param event 快捷键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                StudyWindow.this.hideToTray();
            }
        });
        this.getRootPane().getActionMap().put("previousWord", new AbstractAction() {
            /**
             * 回看一条此前展示的词汇，重新开始该词的完整倒计时。
             * <p>
             *
             * @author Codex
             * @date 2026/12/28
             * @version 1.0.0
             * @param event 快捷键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                StudyWindow.this.showPreviousVisit();
            }
        });
        this.getRootPane().getActionMap().put("nextWord", new AbstractAction() {
            /**
             * 沿历史前进，或按当前数据库次数抽取下一条不同词汇。
             * <p>
             *
             * @author Codex
             * @date 2026/12/28
             * @version 1.0.0
             * @param event 快捷键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                StudyWindow.this.showNextVisit();
            }
        });
    }

    /**
     * 为窗口客户区及其子组件注册左键拖动移动窗口和双击切换倒计时。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param component 当前窗口客户区组件及其任一子组件
     */
    private void registerPauseClickListeners(Component component) {
        MouseAdapter listener = new MouseAdapter() {
            private final int dragThreshold = Math.max(1, DragSource.getDragThreshold());
            private Point pressScreenLocation;
            private Point windowLocation;
            private boolean dragged;

            /**
             * 记录客户区左键按下的位置，作为窗口拖动的起点。
             * <p>
             *
             * @author Codex
             * @date 2026/12/29
             * @version 1.0.0
             * @param event 当前客户区组件收到的鼠标按下事件
             */
            @Override
            public void mousePressed(MouseEvent event) {
                if (event.getButton() == MouseEvent.BUTTON1) {
                    this.pressScreenLocation = event.getLocationOnScreen();
                    this.windowLocation = StudyWindow.this.getLocation();
                    this.dragged = false;
                }
            }

            /**
             * 左键按住移动超过系统阈值后同步移动主窗口。
             * <p>
             *
             * @author Codex
             * @date 2026/12/29
             * @version 1.0.0
             * @param event 当前客户区组件收到的鼠标拖动事件
             */
            @Override
            public void mouseDragged(MouseEvent event) {
                if (null == this.pressScreenLocation || null == this.windowLocation
                        || (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) == 0) {
                    return;
                }
                Point currentScreenLocation = event.getLocationOnScreen();
                int deltaX = currentScreenLocation.x - this.pressScreenLocation.x;
                int deltaY = currentScreenLocation.y - this.pressScreenLocation.y;
                if (!this.dragged && Math.abs(deltaX) < this.dragThreshold && Math.abs(deltaY) < this.dragThreshold) {
                    return;
                }

                this.dragged = true;
                StudyWindow.this.setLocation(this.windowLocation.x + deltaX, this.windowLocation.y + deltaY);
            }

            /**
             * 清除本次左键拖动的鼠标屏幕坐标。
             * <p>
             *
             * @author Codex
             * @date 2026/12/29
             * @version 1.0.0
             * @param event 当前客户区组件收到的鼠标释放事件
             */
            @Override
            public void mouseReleased(MouseEvent event) {
                if (event.getButton() == MouseEvent.BUTTON1) {
                    this.pressScreenLocation = null;
                    this.windowLocation = null;
                }
            }

            /**
             * 纯左键双击客户区时切换倒计时，单击和拖动均不改变播放状态。
             * <p>
             *
             * @author Codex
             * @date 2026/12/29
             * @version 1.0.0
             * @param event 当前客户区组件收到的鼠标点击事件
             */
            @Override
            public void mouseClicked(MouseEvent event) {
                if (this.dragged) {
                    this.dragged = false;
                    return;
                }
                // 只在 Swing 报告左键双击时切换，单击及拖动释放不改变播放状态
                if (event.getButton() == MouseEvent.BUTTON1 && event.getClickCount() == 2) {
                    StudyWindow.this.togglePause();
                }
            }
        };
        component.addMouseListener(listener);
        component.addMouseMotionListener(listener);

        // 鼠标事件只分发给最深层子组件，为客户区每一层都注册监听器
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                this.registerPauseClickListeners(child);
            }
        }
    }

    /**
     * 按配置设置启动坐标，未填写的坐标根据主屏幕可用区域右下角计算。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     */
    private void positionWindow() {
        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int margin = 56;
        int x = Math.max(usableBounds.x, usableBounds.x + usableBounds.width - this.getWidth() - margin);
        int y = Math.max(usableBounds.y, usableBounds.y + usableBounds.height - this.getHeight() - margin);
        this.setLocation(config.getWindowLocation(x, y));
    }

    /**
     * 按 Esc、点击标题栏关闭按钮或窗口最小化时隐藏到通知区域，冻结当前词汇的剩余时间。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    void hideToTray() {
        if (this.closed || this.minimized) {
            return;
        }
        this.freezeCountdown();
        this.minimized = true;
        this.setVisible(false);
    }

    /**
     * 从通知区域还原学习对话框，并按原有剩余时间继续计时。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    void showFromTray() {
        if (this.closed) {
            return;
        }
        if (!this.minimized && this.isVisible() && !WindowsDialogState.isMinimized(this)) {
            this.toFront();
            this.requestFocus();
            return;
        }
        if (!this.minimized && WindowsDialogState.isMinimized(this)) {
            this.hideToTray();
        }

        this.setVisible(true);
        WindowsDialogState.restore(this);
        this.minimized = false;
        this.toFront();
        this.requestFocus();
    }

    /**
     * 在剩余时间走完后只记一次完整展示次数，并自动前进。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void updateCountdown() {
        if (this.closed || this.paused || this.minimized || this.persistenceFailed) {
            return;
        }
        this.currentVisit.remainingNanos = this.deadlineNanos - System.nanoTime();
        if (this.currentVisit.remainingNanos > 0) {
            this.refreshCountdown();
            return;
        }

        this.currentVisit.remainingNanos = 0;
        this.timer.stop();
        try {
            this.currentVisit.counted = true;
            VocabularyEntry updatedEntry = repository.incrementTimes(this.currentVisit.entry);
            this.updateHistoryTimes(updatedEntry);
            this.advanceAfterCompletion();
        } catch (Exception e) {
            this.showPersistenceFailure(e);
        }
    }

    /**
     * 同步本次成功写入的次数到同一进程中保存的全部历史条目。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param updatedEntry SQLite 已确认更新的词汇
     */
    private void updateHistoryTimes(VocabularyEntry updatedEntry) {
        for (StudyVisit visit : history) {
            if (visit.entry.getId() == updatedEntry.getId()) {
                visit.entry = updatedEntry;
            }
        }
    }

    /**
     * 完成计数后沿已有历史前进或抽取新词，抽取失败时保留可见错误状态。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void advanceAfterCompletion() {
        if (this.historyIndex + 1 < history.size()) {
            this.historyIndex++;
            this.currentVisit = history.get(this.historyIndex);
            this.currentVisit.restart(displaySeconds);
        } else if (!this.drawAndAppendNextEntry()) {
            return;
        }
        this.refreshPresentation();
        this.startCurrentVisit();
    }

    /**
     * 向左回看一次展示记录，重新播放完整时长但保留窗口暂停状态。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void showPreviousVisit() {
        if (this.closed || this.persistenceFailed || this.historyIndex == 0) {
            return;
        }
        this.timer.stop();
        this.historyIndex--;
        this.currentVisit = history.get(this.historyIndex);
        this.currentVisit.restart(displaySeconds);
        this.refreshPresentation();
        this.startCurrentVisit();
    }

    /**
     * 向右沿历史前进或按最新次数抽取下一条词汇，失败时保留错误提示。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void showNextVisit() {
        if (this.closed || this.persistenceFailed) {
            return;
        }
        this.timer.stop();
        if (this.historyIndex + 1 < history.size()) {
            this.historyIndex++;
            this.currentVisit = history.get(this.historyIndex);
            this.currentVisit.restart(displaySeconds);
        } else if (!this.drawAndAppendNextEntry()) {
            return;
        }
        this.refreshPresentation();
        this.startCurrentVisit();
    }

    /**
     * 从数据库重新读取次数并追加下一条记录，失败时显示错误并报告未能前进。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @return 成功追加下一条词汇记录时为 true
     */
    private boolean drawAndAppendNextEntry() {
        try {
            List<VocabularyEntry> entries = repository.findAll();
            VocabularyEntry nextEntry = repository.pickNext(entries, currentVisit.entry.getId());
            this.history.subList(this.historyIndex + 1, this.history.size()).clear();
            this.currentVisit = new StudyVisit(nextEntry, displaySeconds);
            this.history.add(this.currentVisit);
            this.historyIndex++;
            return true;
        } catch (Exception e) {
            this.showPersistenceFailure(e);
            return false;
        }
    }

    /**
     * 暂停当前倒计时或从已冻结的剩余时间恢复学习。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void togglePause() {
        if (this.closed || this.persistenceFailed) {
            return;
        }
        this.paused = !this.paused;
        if (this.paused) {
            this.freezeCountdown();
        } else {
            this.startCurrentVisit();
        }
        this.refreshCountdown();
    }

    /**
     * 精确保留当前词汇暂停或最小化瞬间尚未经过的纳秒数。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void freezeCountdown() {
        if (this.timer.isRunning()) {
            this.currentVisit.remainingNanos = Math.max(0, this.deadlineNanos - System.nanoTime());
            this.timer.stop();
        }
    }

    /**
     * 未暂停且窗口还原时按剩余时间启动当前词的倒计时。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private void startCurrentVisit() {
        if (this.closed || this.paused || this.minimized || this.persistenceFailed || this.currentVisit.counted
                || !this.isShowing() || timer.isRunning()) {
            return;
        }
        this.deadlineNanos = System.nanoTime() + this.currentVisit.remainingNanos;
        this.timer.start();
        this.refreshCountdown();
    }

    /**
     * 更新当前词汇，按本轮剩余时间准备罗马字遮罩并重新排版。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     */
    private void refreshPresentation() {
        this.wordLabel.setText(this.currentVisit.entry.getWord());
        // 新一轮展示重新遮罩，零秒延迟直接使用原文
        this.maskedDetail = this.currentVisit.remainingNanos > romajiRevealRemainingNanos
                ? StudyWindow.maskRomaji(this.currentVisit.entry.getDetail()) : null;
        this.displayError = "";
        this.refreshDetailWrapping();
        this.errorLabel.setText("");
        this.errorLabel.setVisible(false);
        this.refreshCountdown();
        this.revalidate();
        this.repaint();
    }

    /**
     * 依据窗口宽度排版当前明细，首次显示和窗口重排共用同一遮罩状态。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     */
    private void refreshDetailWrapping() {
        String detail = null == this.maskedDetail ? this.currentVisit.entry.getDetail() : this.maskedDetail;
        float scale = Math.max(0.35f, Math.min(1f, Math.min(this.getWidth() / 360f, this.getHeight() / 210f)));
        int detailWidth = Math.max(160, Math.min(920, this.getWidth() - 72));
        int wordFontSize = Math.max(1, Math.round(this.config.getWordFontSize() * scale));
        int errorFontSize = Math.max(1, Math.round(this.config.getDetailFontSize() * 0.7f * scale));
        int countdownFontSize = Math.max(1, Math.round(this.config.getCountdownFontSize() * scale));

        // 缩放单词、明细和计时字体，并按窗口宽度重新计算各区域留白
        int availableWordWidth = Math.max(100, this.getWidth() - 80);
        while (wordFontSize > 1) {
            Font wordFont = new Font(this.config.getDisplayFontFamily(), Font.PLAIN, wordFontSize);
            this.wordLabel.setFont(wordFont);
            if (this.wordLabel.getFontMetrics(wordFont).stringWidth(this.currentVisit.entry.getWord())
                    <= availableWordWidth) {
                break;
            }
            wordFontSize--;
        }
        this.wordLabel.setFont(new Font(this.config.getDisplayFontFamily(), Font.PLAIN, wordFontSize));
        this.detailLabel.setBorder(BorderFactory.createEmptyBorder(Math.max(2, Math.round(4 * scale)), 0, 0, 0));
        this.errorLabel.setFont(new Font(this.config.getDisplayFontFamily(), Font.PLAIN, errorFontSize));
        this.errorLabel.setBorder(BorderFactory.createEmptyBorder(Math.max(3, Math.round(12 * scale)),
                Math.max(2, Math.round(8 * scale)), 0, Math.max(2, Math.round(8 * scale))));
        this.countdownLabel.setFont(new Font(this.config.getDisplayFontFamily(), Font.PLAIN, countdownFontSize));
        this.contentPanel.setBorder(BorderFactory.createEmptyBorder(Math.max(2, Math.round(6 * scale)),
                Math.max(6, Math.round(16 * scale)), Math.max(3, Math.round(8 * scale)),
                Math.max(6, Math.round(16 * scale))));
        this.footerPanel.setBorder(BorderFactory.createEmptyBorder(0, Math.max(4, Math.round(12 * scale)),
                Math.max(2, Math.round(6 * scale)), Math.max(5, Math.round(16 * scale))));

        this.errorLabel.setText(StudyWindow.formatDetail(this.displayError, detailWidth,
                this.errorLabel.getFontMetrics(this.errorLabel.getFont())));

        if (this.isShowing()) {
            int contentHeight = this.contentPanel.getHeight();
            int availableHeight = contentHeight - this.contentPanel.getInsets().top - this.contentPanel.getInsets().bottom
                    - this.wordLabel.getPreferredSize().height - this.detailLabel.getInsets().top
                    - (this.errorLabel.isVisible() ? this.errorLabel.getPreferredSize().height : 0) - 2;
            this.fitDetailFont(detail, detailWidth, availableHeight);
        } else {
            // 首次显示前只设置配置字号，避免 Swing 未完成窗口布局时用临时高度缩小明细
            Font configuredDetailFont = new Font(this.config.getDisplayFontFamily(), Font.PLAIN,
                    this.config.getDetailFontSize());
            this.detailLabel.setFont(configuredDetailFont);
            this.detailLabel.setText(StudyWindow.formatDetail(detail, detailWidth,
                    this.detailLabel.getFontMetrics(configuredDetailFont)));
        }
        this.revalidate();
        this.repaint();
    }

    /**
     * 按当前要显示的明细折行，完整高度超出可用空间时逐级缩字。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     * @param detail 当前要显示的明细文本
     * @param detailWidth 折行文字的可用宽度
     * @param availableHeight 折行文字的可用高度
     */
    private void fitDetailFont(String detail, int detailWidth, int availableHeight) {
        int fontSize = this.config.getDetailFontSize();
        while (true) {
            Font detailFont = new Font(this.config.getDisplayFontFamily(), Font.PLAIN, fontSize);
            this.detailLabel.setFont(detailFont);
            this.detailLabel.setText(StudyWindow.formatDetail(detail, detailWidth, this.detailLabel.getFontMetrics(detailFont)));

            // 先检查原字号折行后的完整高度，再决定是否需要缩小字号
            if (this.detailLabel.getPreferredSize().height <= availableHeight || fontSize == 1) {
                return;
            }
            fontSize--;
        }
    }

    /**
     * 遮住首对圆括号内与假名配对的罗马字，保留其他字符和释义。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     * @param detail 数据库中的原始明细
     * @return 遮罩后的明细，没有匹配的读音时为 null
     */
    private static String maskRomaji(String detail) {
        Matcher parentheses = FIRST_PARENTHESIS.matcher(detail);
        if (!parentheses.find()) {
            return null;
        }

        // 只查找首对括号中的读音，避免替换后续括号或释义里的英文
        int contentGroup = parentheses.start(1) >= 0 ? 1 : 2;
        Matcher reading = KANA_AND_ROMAJI.matcher(detail).region(parentheses.start(contentGroup), parentheses.end(contentGroup));
        if (!reading.find()) {
            return null;
        }

        StringBuilder maskedDetail = new StringBuilder(detail.length());
        int start = 0;
        do {
            maskedDetail.append(detail, start, reading.start(1)).append("*****");
            start = reading.end(1);
        } while (reading.find());
        return maskedDetail.append(detail, start, detail.length()).toString();
    }

    /**
     * 按选中字体绘制的实际像素宽度换行，使各行左对齐并将文本块整体居中显示。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param detail 原始数据库明细
     * @param width 明细最大显示宽度
     * @param fontMetrics 当前字号和字体的文字宽度测量器
     * @return 已转义且各行左对齐的 HTML 内容
     */
    private static String formatDetail(String detail, int width, FontMetrics fontMetrics) {
        String normalizedDetail = detail
                .replace("\r\n", "\n")
                .replace("\r", "\n");
        StringBuilder formattedDetail = new StringBuilder("<html><div style='text-align:left'>");
        StringBuilder line = new StringBuilder();
        int lineWidth = 0;
        int maximumWidth = Math.max(1, width);
        for (int characterIndex = 0; characterIndex < normalizedDetail.length();) {
            int codePoint = normalizedDetail.codePointAt(characterIndex);
            characterIndex += Character.charCount(codePoint);
            if ('\n' == codePoint) {
                formattedDetail.append(StudyWindow.escapeHtml(line.toString())).append("<br>");
                line.setLength(0);
                lineWidth = 0;
                continue;
            }

            String character = new String(Character.toChars(codePoint));
            int characterWidth = fontMetrics.stringWidth(character);
            if (line.length() > 0 && lineWidth + characterWidth > maximumWidth) {
                formattedDetail.append(StudyWindow.escapeHtml(line.toString())).append("<br>");
                line.setLength(0);
                lineWidth = 0;
            }
            line.append(character);
            lineWidth += characterWidth;
        }
        return formattedDetail.append(StudyWindow.escapeHtml(line.toString())).append("</div></html>").toString();
    }

    /**
     * 安全转义来自数据库的 HTML 保留字符，保持词汇原样显示。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param value 要展示的单词或错误信息
     * @return 可安全放入 Swing HTML 标签的文本
     */
    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * 按本轮剩余时间更新倒计时，并在达到阈值时揭示罗马字。
     * <p>
     *
     * @author Codex
     * @date 2026/12/31
     * @version 1.0.0
     */
    private void refreshCountdown() {
        long remainingNanos = this.currentVisit.remainingNanos;
        // 达到揭示时间时只切换、重排一次，已结束的展示直接交给换词流程
        if (null != this.maskedDetail && remainingNanos > 0 && remainingNanos <= romajiRevealRemainingNanos) {
            this.maskedDetail = null;
            this.refreshDetailWrapping();
        }
        long remainingSeconds = (remainingNanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND;
        this.countdownLabel.setText(Long.toString(remainingSeconds));
    }

    /**
     * 停止自动轮播并在当前中央内容下显示数据库写入或抽词失败原因。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param exception 抽词或数据库写入错误
     */
    private void showPersistenceFailure(Exception exception) {
        this.persistenceFailed = true;
        this.paused = true;
        this.timer.stop();
        String message = exception.getMessage();
        this.displayError = "学习已暂停：" + (null == message ? exception.getClass().getSimpleName() : message);
        this.errorLabel.setVisible(true);
        this.refreshDetailWrapping();
        this.refreshCountdown();
    }

    /**
     * 停止计时和最小化监视，移除托盘图标并释放 SQLite 连接。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    void closeWindow() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.timer.stop();
        this.systemTrayController.close();
        try {
            this.repository.close();
        } catch (Exception e) {
            System.err.println("关闭日语词库失败：" + e.getMessage());
        }
        this.dispose();
        this.getOwner().dispose();
    }

    /**
     * 持有一条历史展示记录及当前这轮展示需要完成的倒计时。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private static class StudyVisit {

        private VocabularyEntry entry;
        private long remainingNanos;
        private boolean counted;

        /**
         * 初始化一次独立的词汇展示及其完整剩余时间。
         * <p>
         *
         * @author Codex
         * @date 2026/12/28
         * @version 1.0.0
         * @param entry 此次显示的词汇记录
         * @param displaySeconds 本轮完整展示时长，单位为秒
         */
        private StudyVisit(VocabularyEntry entry, int displaySeconds) {
            this.entry = entry;
            this.restart(displaySeconds);
        }

        /**
         * 在历史导航后重置完整时长和本轮是否计过次数。
         * <p>
         *
         * @author Codex
         * @date 2026/12/28
         * @version 1.0.0
         * @param displaySeconds 本轮完整展示时长，单位为秒
         */
        private void restart(int displaySeconds) {
            this.remainingNanos = displaySeconds * NANOS_PER_SECOND;
            this.counted = false;
        }
    }
}
