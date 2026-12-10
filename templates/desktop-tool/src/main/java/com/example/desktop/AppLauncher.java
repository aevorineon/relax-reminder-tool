package com.example.desktop;

/** 普通 Java 入口。原生启动器先处理参数，再进入 JavaFX 生命周期。 */
public final class AppLauncher {
    public static void main(String[] args) {
        var arguments = java.util.Arrays.asList(args);
        if (arguments.contains("--autostart")) System.setProperty("tool.autostart", "true");
        if (arguments.contains("--update-failed")) System.setProperty("tool.updateFailed", "true");
        if (arguments.contains("--smoke-test")) {
            System.setProperty("tool.smoke", "true");
            String home = System.getenv("TOOL_SMOKE_HOME");
            if (home != null) System.setProperty("user.home", home);
        }
        for (int i=0; i+1<args.length; i++)
            if (args[i].equals("--update-token") && args[i+1].matches("[a-f0-9-]{36}")) System.setProperty("tool.updateToken", args[i+1]);
        javafx.application.Application.launch(StarterApplication.class, args);
    }
}
