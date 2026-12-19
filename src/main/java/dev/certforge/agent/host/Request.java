package dev.certforge.agent.host;

record Request(
        String id,
        String command,
        String origin,
        String certificate,
        String hashFunction,
        String hash,
        String documentName
) {
}