package net.frozenorb.qlib.util;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SignTextTest {
    @Test public void normalizesViaRewindAndNativeComponentsOnce() {
        assertEquals("Reply", SignGUI.plainText("{\"text\":\"Reply\"}"));
        assertEquals("Reply", SignGUI.plainText("\"Reply\""));
        assertEquals("测试", SignGUI.plainText("\"测试\""));
        assertEquals("{\"text\":1}", SignGUI.plainText("\"{\\\"text\\\":1}\""));
        assertEquals("unquoted", SignGUI.plainText("unquoted"));
        assertEquals("", SignGUI.plainText("{\"selector\":\"@a\"}"));
    }
}
