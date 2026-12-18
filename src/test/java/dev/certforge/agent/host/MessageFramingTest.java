package dev.certforge.agent.host;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

public class MessageFramingTest {
    @Test
    void readsBackWhatItWrites() throws IOException {
        var out = new ByteArrayOutputStream();
        MessageFraming.write(out, new byte[]{1, 2, 3});
        var in = new ByteArrayInputStream(out.toByteArray());

        assertArrayEquals(new byte[]{1, 2, 3}, MessageFraming.read(in).orElseThrow());
        assertTrue(MessageFraming.read(in).isEmpty());
    }

    @Test
    void rejectsOversizedLength() {
        var in = new ByteArrayInputStream(header(MessageFraming.MAX_LENGTH + 1));
        assertThrows(IOException.class, () -> MessageFraming.read(in));
    }

    @Test
    void rejectsTruncatedMessage() {
        var in = new ByteArrayInputStream(header(10));
        assertThrows(IOException.class, () -> MessageFraming.read(in));
    }

    private static byte[] header(int length) {
        return ByteBuffer.allocate(4).order(ByteOrder.nativeOrder()).putInt(length).array();
    }
}
