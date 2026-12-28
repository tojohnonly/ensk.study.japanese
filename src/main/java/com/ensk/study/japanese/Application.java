package com.ensk.study.japanese;

import com.ensk.study.japanese.config.EsjConfig;
import com.ensk.study.japanese.entity.VocabularyEntry;
import com.ensk.study.japanese.service.VocabularyRepository;
import com.ensk.study.japanese.ui.StudyWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.SQLException;
import java.util.List;

public class Application {

    /**
     * 在 Swing 事件派发线程中加载词库并启动日语学习窗口。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Application::start);
    }

    /**
     * 读取配置、校验词库和学习单词，并展示应用窗口或具体启动错误。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     */
    private static void start() {
        VocabularyRepository repository = null;
        EsjConfig config = null;
        try {
            config = EsjConfig.load();
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            repository = new VocabularyRepository(config);
            List<VocabularyEntry> entries = repository.findAll();
            VocabularyEntry firstEntry = repository.pickNext(entries, null);
            StudyWindow window = new StudyWindow(repository, config, firstEntry);
            window.setVisible(true);
        } catch (Exception e) {
            if (null != repository) {
                try {
                    repository.close();
                } catch (SQLException closeError) {
                    e.addSuppressed(closeError);
                }
            }
            System.err.println("日语学习应用无法启动：" + e.getMessage());
            Application.showStartupError(e, null == config ? "Yu Gothic UI" : config.getDisplayFontFamily());
        }
    }

    /**
     * 在独立 Swing 窗口中展示真实配置或数据库启动错误。
     * <p>
     *
     * @author Codex
     * @date 2026/12/28
     * @version 1.0.0
     * @param exception 启动、配置或词库校验异常
     * @param displayFontFamily 当前配置的界面字体系列
     */
    private static void showStartupError(Exception exception, String displayFontFamily) {
        String message = exception.getMessage();
        String displayMessage = null == message || message.isBlank()
                ? exception.getClass().getSimpleName()
                : message;
        StudyWindow.showStartupError(displayMessage, displayFontFamily);
    }
}
