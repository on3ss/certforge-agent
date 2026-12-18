package dev.certforge.agent.host;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;

public class MessageFraming {
    static final int MAX_LENGTH = 64 * 1024;

    private MessageFraming() {
    }

    /** Empty when the browser has closed the stream. */
    static Optional<byte[]> read(InputStream in) throws IOException {
        byte[] header = in.readNBytes(4);
        if (header.length == 0) return Optional.empty();
        if (header.length < 4) throw new IOException("Truncated message header");

        int length = ByteBuffer.wrap(header).order(ByteOrder.nativeOrder()).getInt();
        if(length < 0 || length > MAX_LENGTH) {
            throw new IOException("Message length out of range: " + length);
        }

        byte[] body = in.readNBytes(length);
        if(body.length < length) throw new IOException("Truncated message body");
        return Optional.of(body);
    }

    static void write(OutputStream out, byte[] message) throws IOException {
        if (message.length > MAX_LENGTH) {
            throw new IOException("Message too large: " + message.length);
        }

        byte[] header = ByteBuffer.allocate(4).order(ByteOrder.nativeOrder()).putInt(message.length).array();
        out.write(header);
        out.write(message);
        out.flush();
    }
}
