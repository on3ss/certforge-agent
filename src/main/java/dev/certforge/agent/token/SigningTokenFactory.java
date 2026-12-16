package dev.certforge.agent.token;

@FunctionalInterface
public interface SigningTokenFactory {
    SigningToken open(TokenCertificate certificate, PinProvider pinProvider,
                      PinStateReader pinStateReader);
}
