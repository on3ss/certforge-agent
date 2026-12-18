package dev.certforge.agent.host;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public final class NativeHost {
    private static final String AGENT_VERSION = "1.0";
    private static final int PROTOCOL_VERSION = 1;

    private static final ObjectMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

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
}
