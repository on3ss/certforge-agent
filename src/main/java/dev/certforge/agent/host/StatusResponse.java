package dev.certforge.agent.host;

record StatusResponse(String id, boolean ok, String agentVersion, int protocolVersion) {
}

