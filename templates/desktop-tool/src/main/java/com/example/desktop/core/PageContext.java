package com.example.desktop.core;

import com.example.desktop.db.PreferenceStore;
import com.example.desktop.utils.MessageUtils;
import javafx.application.*;
import javafx.stage.Stage;

import java.util.Set;
import java.util.concurrent.*;
import java.util.function.*;

/**
 * 页面可用的共用服务。离开页面会取消它启动的任务，迟到的结果不会写回已经销毁的界面。
 * background 的计算在虚拟线程执行，完成回调自动切回 FX 线程；数据库设置仍在完成回调中保存。
 */
public final class PageContext implements AutoCloseable {
    private final Stage owner;
    private final HostServices host;
    private final PreferenceStore preferences;
    private final BooleanSupplier dark;
    private final Set<Thread> tasks = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    public PageContext(Stage owner, HostServices host, PreferenceStore preferences, BooleanSupplier dark) {
        this.owner = owner; this.host = host; this.preferences = preferences; this.dark = dark;
    }
    public PreferenceStore preferences() { return preferences; }
    public Stage owner() { return owner; }
    public void openUrl(String url) { host.showDocument(url); }
    public void message(String text) { if (!closed) MessageUtils.info(owner, dark.getAsBoolean(), text); }

    public <T> void background(Callable<T> computation, Consumer<T> onSuccess) {
        if (closed) return;
        Thread task = Thread.ofVirtual().unstarted(() -> {
            try {
                T result = computation.call();
                Platform.runLater(() -> { if (!closed) onSuccess.accept(result); });
            } catch (InterruptedException cancelled) {
                Thread.currentThread().interrupt();
            } catch (Exception error) {
                Platform.runLater(() -> { if (!closed) message("操作未完成：" + error.getMessage()); });
            } finally { tasks.remove(Thread.currentThread()); }
        });
        tasks.add(task); task.start();
    }
    @Override public void close() { closed = true; tasks.forEach(Thread::interrupt); tasks.clear(); }
}
