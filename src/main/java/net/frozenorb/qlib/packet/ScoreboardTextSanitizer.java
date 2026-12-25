package net.frozenorb.qlib.packet;

import net.frozenorb.qlib.qLib;
import org.bukkit.ChatColor;

import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * Shared client-protocol string sanitizer for 1.7.10 / 1.8.9 scoreboard packets.
 */
public final class ScoreboardTextSanitizer {

    public static final int MAX_TEAM_NAME_LENGTH = 16;
    public static final int MAX_TEAM_PART_LENGTH = 16;
    public static final int MAX_TEAM_ENTRY_LENGTH = 40;

    private static final long WARN_INTERVAL_NANOS = 30_000_000_000L;
    private static final AtomicLong LAST_WARN_NANOS = new AtomicLong(0L);

    private ScoreboardTextSanitizer() {
    }

    public static String clamp(String text, int maxLength) {
        if (text == null || text.isEmpty() || maxLength <= 0) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        int end = maxLength;
        if (end > 0 && end < text.length()
                && Character.isHighSurrogate(text.charAt(end - 1))
                && Character.isLowSurrogate(text.charAt(end))) {
            end--;
        }
        while (end > 0 && text.charAt(end - 1) == ChatColor.COLOR_CHAR) {
            end--;
        }
        return text.substring(0, end);
    }

    public static String clampTeamName(String name, int maxLength) {
        if (name == null || name.isEmpty() || maxLength <= 0) {
            return "";
        }
        if (name.length() <= maxLength) {
            return name;
        }
        if (maxLength <= 5) {
            return clamp(name, maxLength);
        }
        String prefix = clamp(name, maxLength - 5);
        int hash = fnv1a32(name);
        int shortHash = (hash ^ (hash >>> 16)) & 0xFFFF;
        return prefix + "~" + toHex4(shortHash);
    }

    public static String sanitizeTeamName(String source, String name) {
        if (name == null) {
            return "";
        }
        if (name.length() <= MAX_TEAM_NAME_LENGTH) {
            return name;
        }
        String clamped = clampTeamName(name, MAX_TEAM_NAME_LENGTH);
        warnRateLimited(source, "name", clamped, name.length(), clamped.length());
        return clamped;
    }

    public static String sanitizeTeamPart(String source, String field, String context, String value) {
        if (value == null) {
            return "";
        }
        if (value.length() <= MAX_TEAM_PART_LENGTH) {
            return value;
        }
        String clamped = clamp(value, MAX_TEAM_PART_LENGTH);
        warnRateLimited(source, field, context, value.length(), clamped.length());
        return clamped;
    }

    public static String sanitizeTeamEntry(String source, String teamName, String entry) {
        if (entry == null) {
            return "";
        }
        if (entry.length() <= MAX_TEAM_ENTRY_LENGTH) {
            return entry;
        }
        String clamped = clamp(entry, MAX_TEAM_ENTRY_LENGTH);
        warnRateLimited(source, "entry", teamName, entry.length(), clamped.length());
        return clamped;
    }

    private static int fnv1a32(String text) {
        int hash = 0x811c9dc5;
        for (int i = 0; i < text.length(); i++) {
            hash ^= text.charAt(i);
            hash *= 0x01000193;
        }
        return hash;
    }

    private static String toHex4(int value) {
        char[] hex = new char[4];
        for (int i = 3; i >= 0; i--) {
            int nibble = value & 0xF;
            hex[i] = (char) (nibble < 10 ? ('0' + nibble) : ('a' + nibble - 10));
            value >>>= 4;
        }
        return new String(hex);
    }

    private static void warnRateLimited(String source, String field, String context, int before, int after) {
        long now = System.nanoTime();
        long prev = LAST_WARN_NANOS.get();
        if (now - prev >= WARN_INTERVAL_NANOS && LAST_WARN_NANOS.compareAndSet(prev, now)) {
            qLib instance = qLib.getInstance();
            Logger logger = instance != null && instance.getLogger() != null
                    ? instance.getLogger()
                    : Logger.getLogger("qLib");
            logger.warning("[" + source + "] Clamped oversized scoreboard " + field
                    + " (context='" + (context == null ? "" : context) + "', " + before + " -> " + after
                    + " chars) to protect 1.7/1.8 clients.");
        }
    }
}
