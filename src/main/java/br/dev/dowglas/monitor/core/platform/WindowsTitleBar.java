package br.dev.dowglas.monitor.core.platform;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dark native title bar on Windows 10 20H1+/11 (DWM attributes), so the frame matches the dark
 * theme. A no-op elsewhere or if the call fails.
 */
public final class WindowsTitleBar {

    private static final Logger log = LoggerFactory.getLogger(WindowsTitleBar.class);
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
    private static final int DWMWA_CAPTION_COLOR = 35;

    private interface Dwm extends Library {
        int DwmSetWindowAttribute(WinDef.HWND hwnd, int attribute, IntByReference value, int size);
    }

    private WindowsTitleBar() {
    }

    /**
     * @param windowTitle exact title of the (already shown) window
     * @param rgb         caption color as 0xRRGGBB (Windows 11 only)
     */
    public static void applyDark(String windowTitle, int rgb) {
        if (!Os.isWindows()) {
            return;
        }
        try {
            WinDef.HWND hwnd = findOwnWindow(windowTitle);
            if (hwnd == null) {
                log.debug("Janela \"{}\" não encontrada para a barra de título escura", windowTitle);
                return;
            }
            Dwm dwm = Native.load("dwmapi", Dwm.class);
            dwm.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, new IntByReference(1), 4);
            int colorRef = ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF); // COLORREF is 0x00BBGGRR
            dwm.DwmSetWindowAttribute(hwnd, DWMWA_CAPTION_COLOR, new IntByReference(colorRef), 4);
        } catch (RuntimeException | LinkageError e) {
            log.debug("Barra de título escura indisponível: {}", e.toString());
        }
    }

    /** Top-level window of this process with the given title. */
    private static WinDef.HWND findOwnWindow(String title) {
        int ownPid = (int) ProcessHandle.current().pid();
        WinDef.HWND[] found = new WinDef.HWND[1];
        IntByReference pid = new IntByReference();
        char[] buffer = new char[256];
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            User32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
            if (pid.getValue() == ownPid) {
                int len = User32.INSTANCE.GetWindowText(hwnd, buffer, buffer.length);
                if (title.equals(new String(buffer, 0, len))) {
                    found[0] = hwnd;
                    return false;
                }
            }
            return true;
        }, null);
        return found[0];
    }
}
