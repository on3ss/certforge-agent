package dev.certforge.agent;

public record SigningRequest(String origin, String documentName, byte[] digest) {
    public SigningRequest {
        digest = digest.clone();
    }

    @Override
    public byte[] digest() {
        return digest.clone();
    }
}
