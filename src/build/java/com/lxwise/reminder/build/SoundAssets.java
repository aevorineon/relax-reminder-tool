package com.lxwise.reminder.build;

import java.io.ByteArrayInputStream;
import java.nio.file.*;
import javax.sound.sampled.*;

/** 原创短和弦资源的可重复生成器；仅用于资源维护，不进入应用，也不需要媒体库。 */
public final class SoundAssets {
    public static void main(String[] args) throws Exception {
        Path output = Path.of("src/main/resources/sounds");
        Files.createDirectories(output);
        write(output.resolve("morning.wav"), new double[]{523.25, 659.25, 783.99, 659.25, 587.33, 523.25}, 10.0, 2.1);
        write(output.resolve("forest.wav"), new double[]{392, 493.88, 587.33, 493.88, 440, 392}, 10.4, 2.7);
        write(output.resolve("water.wav"), new double[]{659.25, 783.99, 987.77, 880, 783.99, 659.25}, 10.8, 2.3);
    }

    /** 11 kHz 单声道 16 bit PCM：柔和音色所需的频段足够，10 秒解码数据约 220 KB。 */
    private static void write(Path file, double[] notes, double seconds, double decay) throws Exception {
        int rate = 11025, frames = (int) (seconds * rate);
        byte[] pcm = new byte[frames * 2];
        for (int sample = 0; sample < frames; sample++) {
            double time = sample / (double) rate, value = 0;
            // 三个疏落的乐句，尾音自然衰减，避免简单重复短提示音产生的突兀接缝。
            for (int phrase = 0; phrase < 3; phrase++) {
                for (int note = 0; note < notes.length; note++) {
                    double elapsed = time - phrase * 2.8 - note * .39;
                    if (elapsed < 0 || elapsed > 3) continue;
                    double frequency = notes[note] * (phrase == 1 ? .75 : 1);
                    double envelope = Math.min(1, elapsed / .06) * Math.exp(-decay * elapsed);
                    value += (Math.sin(2 * Math.PI * frequency * elapsed)
                            + .08 * Math.sin(4 * Math.PI * frequency * elapsed)) * envelope * .085;
                }
            }
            value *= Math.max(0, Math.min(1, (seconds - time) / 1.3));
            short level = (short) (Math.max(-1, Math.min(1, value)) * 32767);
            pcm[2 * sample] = (byte) level; pcm[2 * sample + 1] = (byte) (level >>> 8);
        }
        AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
        try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(pcm), format, frames)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file.toFile());
        }
        System.out.println(file + ": " + seconds + " s");
    }
}
