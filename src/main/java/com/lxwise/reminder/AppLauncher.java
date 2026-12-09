package com.lxwise.reminder;

public final class AppLauncher {
    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--update-failed"))
            System.setProperty("relax.updateFailed", "true");
        if (java.util.Arrays.asList(args).contains("--autostart"))
            System.setProperty("relax.autostart", "true");
        if (java.util.Arrays.asList(args).contains("--smoke-test")) {
            System.setProperty("relax.test", "true");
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
