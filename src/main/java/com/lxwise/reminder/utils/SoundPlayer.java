package com.lxwise.reminder.utils;

import java.io.*;
import java.nio.file.*;
import java.util.Map;

import javax.sound.sampled.*;

/** 短音效播放器：单实例、播放后释放原生音频资源，不加载媒体解码框架。 */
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

    public static void validate(Path file) throws Exception {
        if (!Files.isRegularFile(file) || Files.size(file) > 8 * 1024 * 1024)
            throw new IllegalArgumentException("请选择 8 MB 内的短音频文件");
        try (var stream = AudioSystem.getAudioInputStream(file.toFile())) {
            double seconds = stream.getFrameLength() / stream.getFormat().getFrameRate();
            if (!Double.isFinite(seconds) || seconds <= 0 || seconds > 30)
                throw new IllegalArgumentException("提示音需在 30 秒以内");
        }
    }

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
