package com.bcsystems.siga.mail;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class MailCredentialCipher {
    private final String configuredKey;
    private SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public MailCredentialCipher(@Value("${app.mail.encryption-key}") String configuredKey) { this.configuredKey = configuredKey; }

    @PostConstruct
    void initialize() {
        try { key = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(configuredKey.getBytes(StandardCharsets.UTF_8)), "AES"); }
        catch (Exception e) { throw new IllegalStateException("No se pudo inicializar el cifrado de correo", e); }
    }

    public String encrypt(String value) {
        try { byte[] iv = new byte[12]; random.nextBytes(iv); Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv)); byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)); byte[] result = new byte[iv.length + encrypted.length]; System.arraycopy(iv, 0, result, 0, iv.length); System.arraycopy(encrypted, 0, result, iv.length, encrypted.length); return Base64.getEncoder().encodeToString(result); }
        catch (Exception e) { throw new IllegalStateException("No se pudo cifrar la credencial", e); }
    }

    public String decrypt(String value) {
        try { byte[] all = Base64.getDecoder().decode(value); byte[] iv = java.util.Arrays.copyOfRange(all, 0, 12); byte[] encrypted = java.util.Arrays.copyOfRange(all, 12, all.length); Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv)); return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8); }
        catch (Exception e) { throw new IllegalStateException("No se pudo descifrar la credencial", e); }
    }
}
