package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.model.SettingsDefaults;
import com.lxwise.reminder.utils.*;

import javafx.geometry.Rectangle2D;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.Map;

class EnhancementsTest {
    @TempDir Path temp;

    @Test
    void defaultsAndBothSettingPagesPersistAcrossRestart() throws Exception {
        Path file = temp.resolve("settings.db");
        try (Store s = new Store(file)) {
            for (var e : SettingsDefaults.VALUES.entrySet())
                assertEquals(e.getValue(), s.get(e.getKey(), "missing"));
            s.putAll(
                    Map.of(
                            "sitMinutes",
                            "42",
                            "goal",
                            "1700",
                            "soundChoice",
                            "森林木琴",
                            "volume",
                            "23",
                            "idle",
                            "false",
                            "days",
                            "每天",
                            "soundFile",
                            "C:/example.wav"));
        }
        try (Store s = new Store(file)) {
            assertEquals("42", s.get("sitMinutes", ""));
            assertEquals("1700", s.get("goal", ""));
            assertEquals("森林木琴", s.get("soundChoice", ""));
            assertEquals("23", s.get("volume", ""));
            assertEquals("false", s.get("idle", ""));
            assertEquals("每天", s.get("days", ""));
            assertEquals("C:/example.wav", s.get("soundFile", ""));
        }
    }

    @Test
    void overlayCardIsCenteredOnPrimaryWithScreensOnEitherSide() {
        var desktop = new Rectangle2D(-1920, 0, 5760, 1080);
        var primary = new Rectangle2D(0, 0, 1920, 1080);
        var card = WindowPlacement.cardBounds(desktop, primary, 640, 340);
        assertEquals(2560, card.getMinX());
        assertEquals(370, card.getMinY());
        assertEquals(
                primary.getMinX() + primary.getWidth() / 2,
                desktop.getMinX() + card.getMinX() + card.getWidth() / 2);
    }

    @Test
    void bundledSoundsAreShortValidPcmAndLocalValidationRejectsBadFiles() throws Exception {
        for (String resource : SoundPlayer.BUILT_INS.values()) {
            Path file = temp.resolve(resource.substring(resource.lastIndexOf('/') + 1));
            try (var input = SoundPlayer.class.getResourceAsStream(resource)) {
                assertNotNull(input);
                Files.copy(input, file);
            }
            assertDoesNotThrow(() -> SoundPlayer.validate(file));
            try (var audio = javax.sound.sampled.AudioSystem.getAudioInputStream(file.toFile())) {
                double seconds = audio.getFrameLength() / audio.getFormat().getFrameRate();
                assertTrue(seconds >= 9.8 && seconds <= 11.0, resource + " duration=" + seconds);
            }
        }
        Path invalid = temp.resolve("bad.wav");
        Files.writeString(invalid, "not audio");
        assertThrows(Exception.class, () -> SoundPlayer.validate(invalid));
    }
}
