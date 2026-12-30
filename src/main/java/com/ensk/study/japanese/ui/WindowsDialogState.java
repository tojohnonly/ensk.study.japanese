package com.ensk.study.japanese.ui;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;

import java.awt.Window;

final class WindowsDialogState {

    /**
     * 禁止创建 Windows 对话框状态工具类实例。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     */
    private WindowsDialogState() {
    }

    /**
     * 查询 Windows 是否已将学习对话框最小化。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param window 学习对话框
     * @return 窗口已最小化时返回 true
     */
    static boolean isMinimized(Window window) {
        if (!Platform.isWindows() || !window.isDisplayable()) {
            return false;
        }

        HWND windowHandle = new HWND(Native.getComponentPointer(window));
        WinUser.WINDOWPLACEMENT placement = new WinUser.WINDOWPLACEMENT();
        placement.length = placement.size();
        if (!User32.INSTANCE.GetWindowPlacement(windowHandle, placement).booleanValue()) {
            return false;
        }
        return placement.showCmd == WinUser.SW_SHOWMINIMIZED || placement.showCmd == WinUser.SW_SHOWMINNOACTIVE;
    }

    /**
     * 通过 Windows 原生窗口接口从最小化状态还原学习对话框。
     * <p>
     *
     * @author Codex
     * @date 2026/12/30
     * @version 1.0.0
     * @param window 学习对话框
     */
    static void restore(Window window) {
        if (Platform.isWindows() && window.isDisplayable()) {
            HWND windowHandle = new HWND(Native.getComponentPointer(window));
            User32.INSTANCE.ShowWindow(windowHandle, WinUser.SW_RESTORE);
        }
    }
}
