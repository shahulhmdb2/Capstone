package com.capstone.fraudcase.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Stable hashing helpers used for deterministic mock signals and payload hashes. */
public final class Hashing {

    private Hashing() {}

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Returns a deterministic unsigned int in [0, bound) derived from the key. */
    public static int bucket(String seed, String key, int bound) {
        String hex = sha256Hex(seed + "|" + key);
        long value = Long.parseUnsignedLong(hex.substring(0, 12), 16);
        return (int) Long.remainderUnsigned(value, bound);
    }

    /** Deterministic double in [0,1). */
    public static double fraction(String seed, String key) {
        return bucket(seed, key, 1_000_000) / 1_000_000.0;
    }

    public static boolean flag(String seed, String key, double probability) {
        return fraction(seed, key) < probability;
    }

    public static String shortHash(String input, int length) {
        return sha256Hex(input).substring(0, Math.min(length, 64));
    }
}
