package Tasks;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Ransomware drill on dummy files: baseline -> attack -> verify -> restore. */
public class IntegrityChecker {
    private static final Path DATA = Paths.get("test_backups");
    private static final Path VAULT = DATA.resolve("vault");     // read-only backup copy
    private static final Path MANIFEST = VAULT.resolve("manifest.txt");
    private static final List<String> FILES =
            List.of("patient_note_01.txt", "patient_note_02.txt", "patient_note_03.txt");
    private static final byte[] KEY = "lab-key-keep-offline".getBytes(); // real system: KMS/HSM

    public static String run(String mode) {
        try {
            return switch (mode) {
                case "baseline" -> baseline();
                case "attack" -> attack();
                case "verify" -> verify();
                case "restore" -> restore();
                default -> "Use: baseline, attack, verify or restore\n";
            };
        } catch (Exception e) {
            return "Error: " + e.getMessage() + " (create the baseline first)\n";
        }
    }

    private static String baseline() throws Exception {
        if (Files.exists(MANIFEST)) return "Backup already exists and is immutable. Not overwritten.\n";
        Files.createDirectories(VAULT);
        StringBuilder list = new StringBuilder();
        for (String f : FILES) {
            Path live = DATA.resolve(f), copy = VAULT.resolve(f);
            if (!Files.exists(live)) Files.writeString(live, "Dummy record " + f);
            Files.copy(live, copy, StandardCopyOption.REPLACE_EXISTING);
            copy.toFile().setReadOnly();
            list.append(f + "=" + sha256(copy) + "\n");
        }
        Files.writeString(MANIFEST, list + "signature=" + sign(list.toString()) + "\n");
        MANIFEST.toFile().setReadOnly();
        return "Baseline and read-only backup saved.\n";
    }

    /** Overwrites ONE dummy file with random bytes to imitate damage. */
    private static String attack() throws IOException {
        byte[] junk = new byte[64];
        new SecureRandom().nextBytes(junk);
        Files.write(DATA.resolve(FILES.get(1)), junk);
        return "Lab attack: " + FILES.get(1) + " overwritten.\n";
    }

    private static Map<String, String> manifest() throws Exception {
        Map<String, String> map = new LinkedHashMap<>();
        StringBuilder signed = new StringBuilder();
        String signature = "";
        for (String line : Files.readAllLines(MANIFEST)) {
            String[] p = line.split("=", 2);
            if (p[0].equals("signature")) signature = p[1];
            else { map.put(p[0], p[1]); signed.append(line + "\n"); }
        }
        if (!sign(signed.toString()).equals(signature)) throw new SecurityException("Manifest was tampered with");
        return map;
    }

    private static boolean matches(Path file, String hash) throws Exception {
        return Files.exists(file) && sha256(file).equals(hash);
    }

    private static String verify() throws Exception {
        StringBuilder out = new StringBuilder();
        for (var e : manifest().entrySet())
            out.append((matches(DATA.resolve(e.getKey()), e.getValue())
                    ? "[OK] " : "[CRITICAL ALERT] Tampering/Ransomware detected! ") + e.getKey() + "\n");
        return out.toString();
    }

    private static String restore() throws Exception {
        for (var e : manifest().entrySet()) {
            Path live = DATA.resolve(e.getKey()), copy = VAULT.resolve(e.getKey());
            if (matches(live, e.getValue())) continue;
            if (!matches(copy, e.getValue())) return "Backup is damaged: " + e.getKey() + ". Use the offline copy.\n";
            Files.write(live, Files.readAllBytes(copy));
        }
        return "Restore complete.\n" + verify();
    }

    private static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }

    private static String sign(String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes()));
    }

    public static void main(String[] args) {
        System.out.print(run(args.length > 0 ? args[0] : ""));
    }
}
