package com.necrozd.client.security;

import com.necrozd.client.NecrozDLCClient;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Authenticity check, not anti-tamper. Verifies the SHA-256 of our own JAR against an
 * Ed25519 signature published next to it. A modified or repacked JAR fails the check.
 *
 * Honest limitation: a determined attacker can patch this class out. The badge helps users
 * tell an official build from a repack; it cannot prevent repackaging.
 */
public final class IntegrityVerifier {

    /** Base64 X.509 DER Ed25519 public key. Empty = development build, no verification. */
    private static final String PUBLIC_KEY_BASE64 = "";

    public enum Status {
        OFFICIAL, MODIFIED, UNSIGNED, DEV, UNKNOWN
    }

    private static volatile Status status = Status.UNKNOWN;
    private static volatile String fingerprint = "";
    private static volatile String shortFingerprint = "";
    private static volatile String detail = "";

    private IntegrityVerifier() {
    }

    public static Status status() {
        return status;
    }

    public static String fingerprint() {
        return fingerprint;
    }

    public static String shortFingerprint() {
        return shortFingerprint;
    }

    public static String detail() {
        return detail;
    }

    public static void initialize() {
        try {
            Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(NecrozDLCClient.MOD_ID);
            if (container.isEmpty()) {
                status = Status.UNKNOWN;
                detail = "mod container unavailable";
                return;
            }
            List<Path> paths = container.get().getOrigin().getPaths();
            Path jar = null;
            for (Path path : paths) {
                if (Files.isRegularFile(path) && path.getFileName().toString().endsWith(".jar")) {
                    jar = path;
                    break;
                }
            }
            if (jar == null) {
                status = Status.DEV;
                detail = "running from classes directory";
                return;
            }

            String hash = sha256(jar);
            fingerprint = hash;
            shortFingerprint = hash.substring(0, 4) + "-" + hash.substring(4, 8)
                    + "-" + hash.substring(hash.length() - 8, hash.length() - 4);

            if (PUBLIC_KEY_BASE64.isBlank()) {
                status = Status.UNSIGNED;
                detail = "no release key configured";
                NecrozDLCClient.LOGGER.info("[necrozd] build fingerprint {}", hash);
                return;
            }

            Path signatureFile = jar.resolveSibling(jar.getFileName() + ".sig");
            if (!Files.isRegularFile(signatureFile)) {
                status = Status.UNSIGNED;
                detail = "signature file missing";
                return;
            }
            String encoded = Files.readString(signatureFile, StandardCharsets.UTF_8).trim();
            status = verify(hash, encoded) ? Status.OFFICIAL : Status.MODIFIED;
            detail = status == Status.OFFICIAL ? "signature valid" : "signature does not match this JAR";
            NecrozDLCClient.LOGGER.info("[necrozd] build authenticity: {} ({})", status, detail);
        } catch (Exception e) {
            status = Status.UNKNOWN;
            detail = e.getClass().getSimpleName();
            NecrozDLCClient.LOGGER.warn("[necrozd] authenticity check failed", e);
        }
    }

    private static boolean verify(String hashHex, String signatureBase64) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(PUBLIC_KEY_BASE64);
        PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(keyBytes));
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(publicKey);
        verifier.update(hashHex.getBytes(StandardCharsets.UTF_8));
        return verifier.verify(Base64.getDecoder().decode(signatureBase64));
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        try (InputStream input = Files.newInputStream(path)) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        StringBuilder out = new StringBuilder(64);
        for (byte b : digest.digest()) {
            out.append(Character.forDigit((b >> 4) & 0xF, 16));
            out.append(Character.forDigit(b & 0xF, 16));
        }
        return out.toString();
    }
}