package com.lxwise.reminder;

/**
 * 原生启动器调用的普通 Java 入口，再转入 JavaFX 生命周期。
 * 启动参数先转成系统属性，控制器据此识别登录启动、升级回滚或构建自检。
 * 它不直接操作窗口或数据库，避免窗口创建前混入业务逻辑。
 */
public final class AppLauncher {
    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--update-failed"))
            System.setProperty("relax.updateFailed", "true");
        if (java.util.Arrays.asList(args).contains("--autostart"))
            System.setProperty("relax.autostart", "true");
        if (java.util.Arrays.asList(args).contains("--smoke-test")) {
            // 自检使用独立用户目录，并关闭托盘、音效、更新检查等对真实桌面的影响。
            System.setProperty("relax.smoke", "true");
            String isolatedHome = System.getenv("RELAX_SMOKE_HOME");
            if (isolatedHome != null) System.setProperty("user.home", isolatedHome);
        }
        for (int i = 0; i + 1 < args.length; i++) {
            if (args[i].equals("--update-token") && args[i + 1].matches("[a-f0-9-]{36}"))
                System.setProperty("relax.updateToken", args[i + 1]);
        }
        javafx.application.Application.launch(ReminderApplication.class, args);
    }
}
