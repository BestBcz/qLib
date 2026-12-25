package net.frozenorb.qlib.nametag;

import net.frozenorb.qlib.packet.ScoreboardTeamPacketMod;
import net.frozenorb.qlib.packet.ScoreboardTextSanitizer;
import net.frozenorb.qlib.tab.FrozenTab;
import net.minecraft.server.v1_7_R4.PacketDataSerializer;
import net.minecraft.server.v1_7_R4.PacketPlayOutScoreboardTeam;
import net.minecraft.util.io.netty.buffer.Unpooled;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.Assert.*;

public class NametagAndTabSanitizationTest {

    @Test
    public void scoreboardTeamPacketModClampsOversizedFieldsAndRoundTrips17Wire() throws Exception {
        ScoreboardTeamPacketMod mod = new ScoreboardTeamPacketMod(
                "oversized_team_name_12345",
                "\u00a77[\u00a78Parkour\u00a77]\u00a74\u00a7l",
                "\u00a7b[Fireball Fight]",
                Collections.singletonList("entry_name_exceeding_forty_characters_1234567890"),
                0);

        Field packetField = ScoreboardTeamPacketMod.class.getDeclaredField("packet");
        packetField.setAccessible(true);
        PacketPlayOutScoreboardTeam packet = (PacketPlayOutScoreboardTeam) packetField.get(mod);

        PacketDataSerializer out = new PacketDataSerializer(Unpooled.buffer(), 5);
        packet.b(out);
        PacketPlayOutScoreboardTeam decoded = new PacketPlayOutScoreboardTeam();
        decoded.a(new PacketDataSerializer(out.duplicate(), 5));

        String decodedName = (String) nmsField("a").get(decoded);
        String decodedPrefix = (String) nmsField("c").get(decoded);
        String decodedSuffix = (String) nmsField("d").get(decoded);
        @SuppressWarnings("unchecked")
        List<String> decodedEntries = new ArrayList<>((java.util.Collection<String>) nmsField("e").get(decoded));

        assertTrue(decodedName.length() <= 16);
        assertTrue(decodedPrefix.length() <= 16);
        assertTrue(decodedSuffix.length() <= 16);
        assertFalse(decodedPrefix.endsWith("\u00a7"));
        assertFalse(decodedSuffix.endsWith("\u00a7"));
        assertEquals(40, decodedEntries.get(0).length());
    }

    @Test
    public void frozenNametagHandlerClampsBeforeCachingAndDeduplicatesConcurrently() throws Exception {
        NametagInfo first = FrozenNametagHandler.getOrCreate(
                "\u00a77[\u00a78Parkour\u00a77]\u00a74\u00a7l",
                "\u00a7b[Fireball Fight]");
        assertTrue(first.getPrefix().length() <= 16);
        assertTrue(first.getSuffix().length() <= 16);
        assertFalse(first.getPrefix().endsWith("\u00a7"));
        assertFalse(first.getSuffix().endsWith("\u00a7"));

        // Re-fetching with the already-clamped values returns the exact same cached NametagInfo.
        NametagInfo second = FrozenNametagHandler.getOrCreate(first.getPrefix(), first.getSuffix());
        assertSame(first, second);

        // Concurrent getOrCreate for the same new key must create only one team without CME.
        String uniquePrefix = "\u00a7aConc" + System.nanoTime() % 10000;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<NametagInfo>> tasks = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                tasks.add(() -> FrozenNametagHandler.getOrCreate(uniquePrefix, "\u00a7b[Fireball]"));
            }
            List<Future<NametagInfo>> futures = pool.invokeAll(tasks);
            NametagInfo expected = futures.get(0).get();
            for (Future<NametagInfo> future : futures) {
                assertSame(expected, future.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void frozenTabFormatEntryPartsRespects16CharLimitWithBoldAndItalicLastColors() throws Exception {
        Method formatEntryParts = FrozenTab.class.getDeclaredMethod("formatEntryParts", String.class);
        formatEntryParts.setAccessible(true);

        // Classic qLib bug: "§b§l" is 4 chars, so suffixPrefix + 14 chars used to be 18 chars (> 16)!
        String boldLong = "\u00a7b\u00a7lVeryLongTabEntryTextExceedingThirtyTwoChars";
        String[] boldParts = (String[]) formatEntryParts.invoke(null, boldLong);
        assertTrue("Prefix must be <= 16, got: " + boldParts[0].length(), boldParts[0].length() <= 16);
        assertTrue("Suffix must be <= 16, got: " + boldParts[1].length(), boldParts[1].length() <= 16);
        assertTrue("Suffix should inherit §b§l", boldParts[1].startsWith("\u00a7b\u00a7l"));
        assertFalse(boldParts[0].endsWith("\u00a7"));
        assertFalse(boldParts[1].endsWith("\u00a7"));

        // Even with color + bold + italic (6 chars), suffix stays <= 16.
        String boldItalicLong = "\u00a74\u00a7l\u00a7o1234567890ABCDEFGHIJKLMNOP";
        String[] biParts = (String[]) formatEntryParts.invoke(null, boldItalicLong);
        assertTrue(biParts[0].length() <= 16);
        assertTrue(biParts[1].length() <= 16);
        assertTrue(biParts[1].startsWith("\u00a74\u00a7l\u00a7o"));
        assertFalse(biParts[0].endsWith("\u00a7"));
        assertFalse(biParts[1].endsWith("\u00a7"));

        // Color code straddling index 15/16 must not leave dangling '§' in prefix.
        String splitAtColor = "123456789012345\u00a7aHelloWorld123456";
        String[] splitParts = (String[]) formatEntryParts.invoke(null, splitAtColor);
        assertEquals("123456789012345", splitParts[0]);
        assertTrue(splitParts[1].length() <= 16);
        assertFalse(splitParts[1].endsWith("\u00a7"));
    }

    @Test
    public void sanitizerAvoidsDanglingColorCodeAndSplitSurrogatePairs() {
        assertEquals("", ScoreboardTextSanitizer.clamp(null, 16));
        assertEquals("\u00a7a1234567890123", ScoreboardTextSanitizer.clamp("\u00a7a1234567890123\u00a7b", 16));
        assertEquals("123456789012345", ScoreboardTextSanitizer.clamp("123456789012345\uD83D\uDD25", 16));
    }

    private static Field nmsField(String name) throws NoSuchFieldException {
        Field field = PacketPlayOutScoreboardTeam.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
