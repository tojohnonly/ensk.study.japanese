package com.ensk.study.japanese.ui;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;

import java.awt.Window;

final class WindowsWindowOpacity {

    private WindowsWindowOpacity() {
    }

    /**
     * 使用 Windows 分层窗口 API 调整原生装饰窗口的整体不透明度。
     * <p>
     *
     * @author Codex
     * @date 2026/12/29
     * @version 1.0.0
     * @param window 已创建原生窗口句柄的桌面窗口
     * @param opacity 0.0 到 1.0 之间的不透明度
     * @throws IllegalStateException 当前平台无法应用所需窗口透明度
     */
    static void apply(Window window, float opacity) {
        if (opacity >= 1.0f) {
            return;
        }
        if (!Platform.isWindows()) {
            window.setOpacity(opacity);
            return;
        }

        HWND windowHandle = new HWND(Native.getComponentPointer(window));
        int extendedStyle = User32.INSTANCE.GetWindowLong(windowHandle, WinUser.GWL_EXSTYLE);
        if (0 == (extendedStyle & WinUser.WS_EX_LAYERED)) {
            User32.INSTANCE.SetWindowLong(windowHandle, WinUser.GWL_EXSTYLE,
                    extendedStyle | WinUser.WS_EX_LAYERED);
        }
        byte alpha = (byte) Math.round(opacity * 255);
        if (!User32.INSTANCE.SetLayeredWindowAttributes(windowHandle, 0, alpha, WinUser.LWA_ALPHA)) {
            throw new IllegalStateException("Windows 无法为主窗口应用透明度。");
        }
    }
}
