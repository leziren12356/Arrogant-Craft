package dev.arrogant.modes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Plain UTF-8, independent of world datafixers. Never truncate a working file on a failed write. */
final class ModeStore {
    private ModeStore() {}

    static PackMode read(Path file, PackMode fallback) throws IOException {
        try {
            return PackMode.fromId(Files.readString(file, StandardCharsets.UTF_8).replace("\uFEFF", ""));
        } catch (NoSuchFileException missing) {
            return fallback;
        } catch (IllegalArgumentException badValue) {
            throw new IOException("Expected casual, classic or expert in " + file, badValue);
        }
    }

    static void write(Path file, PackMode mode) throws IOException {
        Files.createDirectories(file.getParent());
        Path staged = Files.createTempFile(file.getParent(), "arrogant_modes_", ".tmp");
        try {
            Files.writeString(staged, mode.id() + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(staged, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staged);
        }
    }
}
