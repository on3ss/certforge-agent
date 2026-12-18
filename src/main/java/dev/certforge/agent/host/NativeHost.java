package dev.certforge.agent.host;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Optional;

public final class NativeHost {
    private static final String AGENT_VERSION = "1.0";
    private static final int PROTOCOL_VERSION = 1;

    private static final ObjectMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static void main(String[] args) throws IOException {
        InputStream in = System.in;
        OutputStream out = System.out;
        System.setOut(System.err);   // anything that prints to "stdout" now goes to stderr
        new NativeHost().run(in, out);
    }

    byte[] handle(byte[] message) {
        Request request;
        try {
            request = mapper.readValue(message, Request.class);
        } catch (JacksonException e) {
            return error(null, "BAD_REQUEST");
        }

        if (request == null || request.command() == null) {
            return error(request == null ? null : request.id(), "BAD_REQUEST");
        }

        return switch (request.command()) {
            case "status" ->
                    mapper.writeValueAsBytes(new StatusResponse(request.id(), true, AGENT_VERSION, PROTOCOL_VERSION));
            default -> error(request.id(), "UNKNOWN_COMMAND");
        };
    }

    private byte[] error(String id, String code) {
        return mapper.writeValueAsBytes(new ErrorResponse(id, false, code));
    }

    void run(InputStream in, OutputStream out) throws IOException {
        Optional<byte[]> request;
        while ((request = MessageFraming.read(in)).isPresent()) {
            MessageFraming.write(out, handle(request.get()));
        }
    }
}
