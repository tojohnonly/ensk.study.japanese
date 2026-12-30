package com.ensk.study.japanese.ui;

import com.ensk.study.japanese.config.EsjConfig;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;

final class TrayExitDialog extends JDialog {

    private static final int DIALOG_WIDTH = 74;
    private static final int DIALOG_HEIGHT = 26;
    private static final int POINTER_GAP = 18;
    private static final int RIGHT_OFFSET = 8;
    private final JButton exitButton;

    /**
     * 创建使用主界面颜色和字体的单按钮托盘退出弹窗。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param owner 提供隐藏任务栏所有者的学习窗口
     * @param config 主界面和退出弹窗共用的显示配置
     * @param exitAction 点击 Exit 后执行的程序退出流程
     */
    TrayExitDialog(StudyWindow owner, EsjConfig config, Runnable exitAction) {
        super(owner.getOwner(), Dialog.ModalityType.MODELESS);
        this.setUndecorated(true);
        this.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        boolean supportsSmoothCorners = this.getGraphicsConfiguration().getDevice()
                .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        this.setBackground(supportsSmoothCorners ? new Color(0, 0, 0, 0) : config.getBackgroundColor());
        this.setAlwaysOnTop(true);
        this.setAutoRequestFocus(true);
        this.setFocusableWindowState(true);
        this.getRootPane().setOpaque(false);
        this.getLayeredPane().setOpaque(false);

        JPanel content = new JPanel(new GridBagLayout()) {
            /**
             * 使用抗锯齿绘制与主界面同色的圆角弹窗背景。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param graphics Swing 提供的面板绘图上下文
             */
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D graphics2D = (Graphics2D) graphics.create();
                graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics2D.setColor(config.getBackgroundColor());
                graphics2D.fill(new RoundRectangle2D.Float(0.5f, 0.5f, this.getWidth() - 1f,
                        this.getHeight() - 1f, 8f, 8f));
                graphics2D.dispose();
            }
        };
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));

        Color backgroundColor = config.getBackgroundColor();
        this.exitButton = new JButton("Exit");
        this.exitButton.setUI(new BasicButtonUI());
        this.exitButton.setPreferredSize(new Dimension(60, 20));
        this.exitButton.setFont(new Font(config.getDisplayFontFamily(), Font.PLAIN, 12));
        this.exitButton.setForeground(config.getTextColor());
        this.exitButton.setBackground(backgroundColor);
        this.exitButton.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        this.exitButton.setBorderPainted(false);
        this.exitButton.setFocusPainted(false);
        this.exitButton.setContentAreaFilled(true);
        this.exitButton.setRolloverEnabled(true);
        // 按钮背景始终与卡片一致，悬停时用红色文字提示可点击
        this.exitButton.getModel().addChangeListener(event -> this.exitButton.setForeground(
                this.exitButton.getModel().isRollover() ? Color.RED : config.getTextColor()));
        this.exitButton.addActionListener(event -> exitAction.run());
        content.add(this.exitButton);
        this.setContentPane(content);
        this.setSize(DIALOG_WIDTH, DIALOG_HEIGHT);
        this.getRootPane().setBorder(BorderFactory.createEmptyBorder());
        if (!supportsSmoothCorners) {
            try {
                this.setShape(new RoundRectangle2D.Double(0, 0, DIALOG_WIDTH, DIALOG_HEIGHT, 8, 8));
            } catch (UnsupportedOperationException ignored) {
                // 使用平台默认矩形边缘，确保透明度不可用时仍能打开退出弹窗
            }
        }
        this.registerEscapeShortcut();
        this.addWindowFocusListener(new WindowAdapter() {
            /**
             * 弹窗失去焦点后收起，保留主窗口和倒计时状态。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param event 弹窗焦点变化事件
             */
            @Override
            public void windowLostFocus(WindowEvent event) {
                SwingUtilities.invokeLater(TrayExitDialog.this::dispose);
            }
        });
    }

    /**
     * 将弹窗放在点击点右上方并限制在所在显示器范围内。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param clickLocation 托盘鼠标右键的屏幕坐标
     */
    void showAbove(Point clickLocation) {
        Rectangle screenBounds = this.getScreenBounds(clickLocation);
        int x = clickLocation.x - this.getWidth() / 2 + RIGHT_OFFSET;
        int y = clickLocation.y - this.getHeight() - POINTER_GAP;
        int maxX = screenBounds.x + screenBounds.width - this.getWidth();
        int maxY = screenBounds.y + screenBounds.height - this.getHeight();
        this.setLocation(Math.max(screenBounds.x, Math.min(x, maxX)),
                Math.max(screenBounds.y, Math.min(y, maxY)));
        this.setVisible(true);
        this.toFront();
        this.requestFocus();
        this.exitButton.requestFocusInWindow();
    }

    /**
     * 选择点击点所在显示器的屏幕范围，保证弹窗能贴近任务栏图标显示。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param location 右键点击的全局屏幕位置
     * @return 点击点所在显示器的屏幕边界
     */
    private Rectangle getScreenBounds(Point location) {
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (GraphicsDevice device : environment.getScreenDevices()) {
            GraphicsConfiguration graphicsConfiguration = device.getDefaultConfiguration();
            Rectangle screenBounds = graphicsConfiguration.getBounds();
            if (screenBounds.contains(location)) {
                return screenBounds;
            }
        }
        return environment.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
    }

    /**
     * 注册 Escape 快捷键，用于收起弹窗而不退出学习程序。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    private void registerEscapeShortcut() {
        this.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "dismissTrayExitDialog");
        this.getRootPane().getActionMap().put("dismissTrayExitDialog", new AbstractAction() {
            /**
             * 收起退出弹窗，不修改学习窗口或倒计时。
             * <p>
             *
             * @author Codex
             * @date 2026/12/30
             * @version 1.0.0
             * @param event Escape 快捷键事件
             */
            @Override
            public void actionPerformed(ActionEvent event) {
                TrayExitDialog.this.dispose();
            }
        });
    }
}
