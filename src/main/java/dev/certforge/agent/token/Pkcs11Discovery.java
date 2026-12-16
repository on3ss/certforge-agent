package dev.certforge.agent.token;

import sun.security.pkcs11.wrapper.*;

import java.io.ByteArrayInputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static sun.security.pkcs11.wrapper.PKCS11Constants.*;

public class Pkcs11Discovery implements CertificateDiscovery {

    private static final int FIND_BATCH_SIZE = 64;

    @Override
    public List<TokenCertificate> find(String library) throws Exception {

        List<TokenCertificate> found = new ArrayList<>();

        PKCS11 p11 = open(library);

        CertificateFactory certificateFactory =
                CertificateFactory.getInstance("X.509");

        for (long slot : p11.C_GetSlotList(true)) {

            CK_TOKEN_INFO info = p11.C_GetTokenInfo(slot);

            if ((info.flags & CKF_TOKEN_INITIALIZED) == 0) {
                continue;
            }

            PinState pinState = resolvePinState(info.flags);

            String tokenLabel = decode(info.label);
            String tokenSerial = decode(info.serialNumber);

            long session = p11.C_OpenSession(
                    slot,
                    CKF_SERIAL_SESSION,
                    null,
                    null
            );

            try {
                List<Long> certificates = findObjects(
                        p11,
                        session,
                        new CK_ATTRIBUTE[]{
                                new CK_ATTRIBUTE(CKA_CLASS, CKO_CERTIFICATE),
                                new CK_ATTRIBUTE(CKA_CERTIFICATE_TYPE, CKC_X_509)
                        }
                );

                for (long handle : certificates) {

                    CK_ATTRIBUTE[] attributes = {
                            new CK_ATTRIBUTE(CKA_ID),
                            new CK_ATTRIBUTE(CKA_VALUE)
                    };

                    p11.C_GetAttributeValue(
                            session,
                            handle,
                            attributes
                    );

                    byte[] objectId = attributes[0].getByteArray();
                    byte[] der = attributes[1].getByteArray();

                    if (objectId == null || objectId.length == 0 ||
                            der == null || der.length == 0) {
                        continue;
                    }

                    X509Certificate certificate;

                    try {
                        certificate = (X509Certificate)
                                certificateFactory.generateCertificate(
                                        new ByteArrayInputStream(der)
                                );
                    } catch (Exception e) {
                        // Ignore malformed certificate objects.
                        continue;
                    }

                    boolean[] usage = certificate.getKeyUsage();
                    if (usage == null || !(usage[0] || usage[1])) continue;

                    found.add(new TokenCertificate(
                            library,
                            slot,
                            tokenLabel,
                            tokenSerial,
                            HexFormat.of().formatHex(objectId),
                            certificate,
                            pinState
                    ));
                }

            } finally {
                p11.C_CloseSession(session);
            }
        }

        return found;
    }

    @Override
    public PinState readPinState(String library, long slotId) throws Exception {
        PKCS11 p11 = open(library);
        CK_TOKEN_INFO info = p11.C_GetTokenInfo(slotId);

        return resolvePinState(info.flags);
    }

    @Override
    public String readTokenSerial(String library, long slotId) throws Exception {
        PKCS11 p11 = open(library);
        CK_TOKEN_INFO info = p11.C_GetTokenInfo(slotId);

        return decode(info.serialNumber);
    }

    private PinState resolvePinState(long flags) {
        if ((flags & CKF_USER_PIN_LOCKED) != 0) {
            return PinState.PIN_LOCKED;
        }

        if ((flags & CKF_USER_PIN_FINAL_TRY) != 0) {
            return PinState.PIN_FINAL_TRY;
        }

        if ((flags & CKF_USER_PIN_COUNT_LOW) != 0) {
            return PinState.PIN_COUNT_LOW;
        }

        return PinState.PIN_OK;
    }

    private PKCS11 open(String library) throws Exception {
        CK_C_INITIALIZE_ARGS init = new CK_C_INITIALIZE_ARGS();
        init.flags = CKF_OS_LOCKING_OK;

        return PKCS11.getInstance(
                library,
                "C_GetFunctionList",
                init,
                false
        );
    }

    private List<Long> findObjects(
            PKCS11 p11,
            long session,
            CK_ATTRIBUTE[] template
    ) throws Exception {

        List<Long> handles = new ArrayList<>();

        p11.C_FindObjectsInit(session, template);

        try {
            while (true) {

                long[] batch = p11.C_FindObjects(
                        session,
                        FIND_BATCH_SIZE
                );

                if (batch == null || batch.length == 0) {
                    break;
                }

                for (long handle : batch) {
                    handles.add(handle);
                }
            }

        } finally {
            p11.C_FindObjectsFinal(session);
        }

        return handles;
    }

    private String decode(char[] value) {
        return new String(value).trim();
    }
}
