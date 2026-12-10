package com.lxwise.reminder.utils;

import java.io.*;
import java.nio.file.*;
import java.util.Map;

import javax.sound.sampled.*;

/**
 * 使用 JDK Java Sound 播放短音效，不额外引入媒体解码框架。
 * 每个播放器最多保留一个 Clip（系统音频缓冲）；新播放替换旧播放，结束后释放。
 * generation 是请求序号：后台加载完成时如果序号已过期，就丢弃，防止关闭后突然出声。
 */
public final class SoundPlayer implements AutoCloseable {
    public static final Map<String, String> BUILT_INS =
            Map.of(
                    "晨光钢琴",
                    "/sounds/morning.wav",
                    "森林木琴",
                    "/sounds/forest.wav",
                    "水滴和弦",
                    "/sounds/water.wav");
    private Clip active;
    private long generation;

    /** 本地音频最多 8 MB、30 秒，先验证再打开，限制解码和音频缓冲内存。 */
    public static void validate(Path file) throws Exception {
        if (!Files.isRegularFile(file) || Files.size(file) > 8 * 1024 * 1024)
            throw new IllegalArgumentException("请选择 8 MB 内的短音频文件");
        try (var stream = AudioSystem.getAudioInputStream(file.toFile())) {
            double seconds = stream.getFrameLength() / stream.getFormat().getFrameRate();
            if (!Double.isFinite(seconds) || seconds <= 0 || seconds > 30)
                throw new IllegalArgumentException("提示音需在 30 秒以内");
        }
    }

    /** volume 为 0—100；加载在虚拟线程进行，不阻塞按钮和倒计时刷新。 */
    public synchronized void play(String choice, String file, int volume) {
        long request = ++generation;
        if (active != null) {
            active.close();
            active = null;
        }
        if (volume <= 0) return;
        Thread.startVirtualThread(() -> {
            try {
                if (choice.equals("本地文件")) validate(Path.of(file));
                try (var stream =
                        choice.equals("本地文件")
                                ? AudioSystem.getAudioInputStream(new File(file))
                                : AudioSystem.getAudioInputStream(
                                        SoundPlayer.class.getResource(
                                                BUILT_INS.getOrDefault(
                                                        choice, "/sounds/morning.wav")))) {
                    Clip clip = AudioSystem.getClip();
                    clip.open(stream);
                    synchronized (this) {
                        if (request != generation) {
                            clip.close();
                            return;
                        }
                        active = clip;
                    }
                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        var gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                        gain.setValue(
                                Math.max(
                                        gain.getMinimum(),
                                        (float) (20 * Math.log10(volume / 100.0))));
                    }
                    clip.addLineListener(e -> {
                        if (e.getType() == LineEvent.Type.STOP) {
                            clip.close();
                            synchronized (this) {
                                if (active == clip) active = null;
                            }
                        }
                    });
                    clip.start();
                }
            } catch (Exception e) {
                System.err.println("提示音播放失败: " + e.getMessage());
            }
        });
    }

    public synchronized void close() {
        generation++;
        if (active != null) {
            active.close();
            active = null;
        }
    }
}
