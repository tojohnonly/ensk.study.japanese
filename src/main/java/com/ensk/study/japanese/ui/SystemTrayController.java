package com.ensk.study.japanese.ui;

import com.ensk.study.japanese.config.EsjConfig;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AWTException;
import java.awt.Image;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

final class SystemTrayController {

    private static final int MINIMIZE_POLL_MILLISECONDS = 100;
    private final StudyWindow window;
    private final EsjConfig config;
    private final SystemTray systemTray;
    private final TrayIcon trayIcon;
    private final Timer minimizeMonitor;
    private TrayExitDialog exitDialog;

    /**
     * 注册通知区域图标和主界面风格的退出弹窗，并监视原生对话框的最小化状态。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param window 可由托盘图标重新显示的学习对话框
     * @param config 主界面和退出弹窗共用的外观配置
     * @param applicationIcon 窗口和通知区域共用的应用图标
     * @throws AWTException 系统不支持通知区域或无法添加图标
     */
    SystemTrayController(StudyWindow window, EsjConfig config, Image applicationIcon) throws AWTException {
        if (!SystemTray.isSupported()) {
            throw new AWTException("当前系统不支持通知区域图标。");
        }
        this.window = window;
        this.config = config;
        this.systemTray = SystemTray.getSystemTray();

        // 右键菜单由 Swing 弹窗替代，托盘图标仅保留左右键事件
        this.trayIcon = new TrayIcon(applicationIcon, "Ensk's Japanese");
        trayIcon.setImageAutoSize(true);
        trayIcon.addMouseListener(new MouseAdapter() {
            /**
             * 左键单击恢复学习窗口，右键单击在指针上方显示退出弹窗。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param event 通知区域图标收到的鼠标事件
             */
            @Override
            public void mouseClicked(MouseEvent event) {
                if (MouseEvent.BUTTON1 == event.getButton()) {
                    window.showFromTray();
                } else if (MouseEvent.BUTTON3 == event.getButton()) {
                    PointerInfo pointerInfo = MouseInfo.getPointerInfo();
                    Point clickLocation = null == pointerInfo
                            ? new Point(event.getXOnScreen(), event.getYOnScreen())
                            : pointerInfo.getLocation();
                    SwingUtilities.invokeLater(() -> SystemTrayController.this.showExitDialog(clickLocation));
                }
            }
        });

        // 托盘图标注册成功后再启动最小化监视
        systemTray.add(trayIcon);
        this.minimizeMonitor = new Timer(MINIMIZE_POLL_MILLISECONDS, event -> this.checkMinimizeState());
        minimizeMonitor.start();
    }

    /**
     * 在托盘点击点上方创建或移动唯一的退出弹窗。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param clickLocation 托盘鼠标右键的屏幕坐标
     */
    private void showExitDialog(Point clickLocation) {
        if (null == this.exitDialog || !this.exitDialog.isDisplayable()) {
            this.exitDialog = new TrayExitDialog(this.window, this.config, this.window::closeWindow);
        }
        this.exitDialog.showAbove(clickLocation);
    }

    /**
     * 将系统检测到的原生最小化状态转换为隐藏到通知区域。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    private void checkMinimizeState() {
        if (this.window.isVisible() && WindowsDialogState.isMinimized(this.window)) {
            this.window.hideToTray();
        }
    }

    /**
     * 停止最小化监视并移除通知区域图标。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    void close() {
        this.minimizeMonitor.stop();
        if (null != this.exitDialog) {
            this.exitDialog.dispose();
            this.exitDialog = null;
        }
        this.systemTray.remove(this.trayIcon);
    }
}
