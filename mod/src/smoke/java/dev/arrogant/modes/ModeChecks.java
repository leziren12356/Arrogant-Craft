package dev.arrogant.modes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public final class ModeChecks {
    private ModeChecks() {}

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("arrogant-modes-test-");
        Path first = dir.resolve("first.txt");
        Path second = dir.resolve("second.txt");
        try {
            verify(ModeStore.read(first, PackMode.CLASSIC), PackMode.CLASSIC);
            verify(ModeStore.read(first, null), null);
            ModeStore.write(second, PackMode.EXPERT);
            for (PackMode mode : PackMode.values()) {
                ModeStore.write(first, mode);
                verify(ModeStore.read(first, null), mode);
                verify(ModeStore.read(second, null), PackMode.EXPERT);
            }
            Files.writeString(first, "\uFEFF Casual\r\n");
            verify(ModeStore.read(first, null), PackMode.CASUAL);
            Files.writeString(first, "broken");
            try {
                ModeStore.read(first, PackMode.CLASSIC);
                throw new AssertionError("Invalid mode overwritten");
            } catch (IOException expected) {
                verify(Files.readString(first), "broken");
            }
        } finally {
            Files.deleteIfExists(first);
            Files.deleteIfExists(second);
            Files.delete(dir);
        }

        String prefix = "mod/arrogant_modes:mode_packs/";
        String casual = prefix + "casual";
        String expert = prefix + "expert";
        List<String> all = List.of("vanilla", casual, expert, "file/extra");
        var existing = List.of("vanilla", casual, "file/extra");
        var selected = ModeContent.selectPacks(existing, all, PackMode.EXPERT);
        verify(selected, List.of("vanilla", "file/extra", expert));
        verify(ModeContent.selectPacks(selected, all, PackMode.EXPERT), selected);
        verify(ModeContent.selectPacks(selected, all, PackMode.CLASSIC), List.of("vanilla", "file/extra"));
        try {
            ModeContent.selectPacks(existing, existing, PackMode.EXPERT);
            throw new AssertionError("Missing pack accepted");
        } catch (IllegalStateException expected) {
            verify(expected.getMessage().contains(expert), true);
        }
    }

    private static void verify(Object actual, Object expected) {
        if (!Objects.equals(actual, expected)) throw new AssertionError(actual + " != " + expected);
    }
}
