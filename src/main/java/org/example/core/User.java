package org.example.core;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.UUID;

public final class User {
    static final int SALT_BYTES = 16;
    static final int HASH_BYTES = 32;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int HASH_ITERATIONS = 600_000;

    private final UUID uuid;
    private Wallet wallet = new Wallet(0, 0);
    private final String login;
    private final byte[] salt;
    private final byte[] passwordHash;

    User(String login, char[] password) {
        this.uuid = UUID.randomUUID();
        this.login = login;
        this.salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        this.passwordHash = hash(password, salt);
    }

    User(UUID uuid, String login, byte[] salt, byte[] passwordHash) {
        this.uuid = uuid;
        this.login = login;
        this.salt = salt.clone();
        this.passwordHash = passwordHash.clone();
    }

    byte[] salt() {
        return salt.clone();
    }

    byte[] passwordHash() {
        return passwordHash.clone();
    }

    public UUID uuid() {
        return uuid;
    }

    public String login() {
        return login;
    }

    public Wallet wallet() {
        return wallet;
    }

    public void importWallet(Wallet imported) {
        if (!wallet.isEmpty()) {
            throw new IllegalStateException("Импорт доступен только в пустой кошелёк.");
        }
        wallet = Objects.requireNonNull(imported);
    }

    boolean matchesPassword(char[] password) {
        return MessageDigest.isEqual(passwordHash, hash(password, salt));
    }

    private static byte[] hash(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, HASH_ITERATIONS, HASH_BYTES * Byte.SIZE);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Не удалось обработать пароль.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
