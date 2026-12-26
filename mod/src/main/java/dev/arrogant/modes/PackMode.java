package dev.arrogant.modes;

import java.util.Locale;

/** One authoritative setting per running world. The client cache is display-only. */
public enum PackMode {
    CASUAL("休闲"), CLASSIC("经典"), EXPERT("专家");

    private static volatile PackMode current = CLASSIC;
    private final String title;

    PackMode(String title) {
        this.title = title;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String title() {
        return title;
    }

    public static PackMode current() {
        return current;
    }

    static void publish(PackMode mode) {
        current = mode;
    }

    public static PackMode fromId(String id) {
        return valueOf(id.trim().toUpperCase(Locale.ROOT));
    }
}
