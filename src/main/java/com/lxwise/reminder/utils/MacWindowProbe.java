package com.lxwise.reminder.utils;

import com.sun.jna.*;

/**
 * 通过 JNA 调用 macOS CoreGraphics / CoreFoundation，提供空闲与全屏判断。
 * 只读取窗口几何，不读取屏幕图像、标题或其他应用内容；仅由 macOS 分支触发加载。
 * 名称含 Create/Copy 的原生调用会转交资源所有权，必须在 finally 中 CFRelease，
 * 普通 Get 返回的借用指针不能单独释放，避免内存泄漏或重复释放。
 */
final class MacWindowProbe {
    interface Graphics extends Library {
        Graphics INSTANCE =
                Native.load(
                        "/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics",
                        Graphics.class);

        double CGEventSourceSecondsSinceLastEventType(int state, int type);

        Pointer CGWindowListCopyWindowInfo(int options, int relative);
    }

    interface Foundation extends Library {
        Foundation INSTANCE =
                Native.load(
                        "/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation",
                        Foundation.class);

        NativeLong CFArrayGetCount(Pointer array);

        Pointer CFArrayGetValueAtIndex(Pointer array, NativeLong index);

        Pointer CFDictionaryGetValue(Pointer dictionary, Pointer key);

        Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding);

        boolean CFNumberGetValue(Pointer number, int type, double[] value);

        void CFRelease(Pointer value);
    }

    private MacWindowProbe() {}

    static double idleSeconds() {
        return Graphics.INSTANCE.CGEventSourceSecondsSinceLastEventType(0, -1);
    }

    private static Pointer get(Pointer dict, String key) {
        var cf = Foundation.INSTANCE;
        Pointer string = cf.CFStringCreateWithCString(null, key, 0x08000100);
        try {
            return cf.CFDictionaryGetValue(dict, string);
        } finally {
            cf.CFRelease(string);
        }
    }

    private static double number(Pointer dict, String key) {
        Pointer number = get(dict, key);
        if (number == null) return 0;
        double[] value = {0};
        Foundation.INSTANCE.CFNumberGetValue(number, 13, value);
        return value[0];
    }

    static boolean fullscreen() {
        var cf = Foundation.INSTANCE;
        Pointer windows = Graphics.INSTANCE.CGWindowListCopyWindowInfo(1 | 16, 0);
        if (windows == null) return false;
        try {
            long count = cf.CFArrayGetCount(windows).longValue();
            for (int i = 0; i < count; i++) {
                Pointer window = cf.CFArrayGetValueAtIndex(windows, new NativeLong(i));
                if (number(window, "kCGWindowLayer") != 0) continue;
                Pointer bounds = get(window, "kCGWindowBounds");
                if (bounds == null) continue;
                double width = number(bounds, "Width"), height = number(bounds, "Height");
                for (var device :
                        java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                                .getScreenDevices()) {
                    var screen = device.getDefaultConfiguration().getBounds();
                    if (width >= screen.width && height >= screen.height) return true;
                }
                return false;
            }
            return false;
        } finally {
            cf.CFRelease(windows);
        }
    }
}
