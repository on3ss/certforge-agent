package dev.certforge.agent.host;

import java.util.List;

record CertificateResponse(String id, boolean ok, String certificate, List<String> hashFunctions) {
}
