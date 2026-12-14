package dev.certforge.agent.ui.swing;

import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.cert.X509Certificate;

public final class CertificateRenderer
        extends DefaultListCellRenderer {

    @Override
    public Component getListCellRendererComponent(
            JList<?> list,
            Object value,
            int index,
            boolean selected,
            boolean focused
    ) {
        super.getListCellRendererComponent(
                list, value, index, selected, focused
        );

        TokenCertificate token = (TokenCertificate) value;
        X509Certificate certificate = token.certificate();

        String subject = certificate.getSubjectX500Principal()
                .getName();

        String issuer = certificate.getIssuerX500Principal()
                .getName();

        String validity = certificate.getNotAfter().toString();

        setText("""
                <html>
                <b>%s</b><br>
                Token: %s &nbsp; | &nbsp; Serial: %s<br>
                Issuer: %s<br>
                Valid until: %s
                </html>
                """.formatted(
                escape(subject),
                escape(token.tokenLabel()),
                escape(token.tokenSerial()),
                escape(issuer),
                escape(validity)
        ));

        setBorder(new EmptyBorder(12, 14, 12, 14));

        return this;
    }

    private String escape(String value) {
        if (value == null) return "";

        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}