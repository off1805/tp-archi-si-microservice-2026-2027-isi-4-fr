package fr.santeplus.gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Mini-implémentation JWT (HS256) sans dépendance externe — suffisante pour le TP.
 * En production on utiliserait un fournisseur d'identité (Keycloak, Auth0…).
 */
@Component
public class TokenService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    @Value("${security.jwt.secret:santeplus-tp-secret-key-2026-microservices-demo}")
    private String secret;

    @Value("${security.jwt.ttl-secondes:3600}")
    private long ttlSecondes;

    /** Émet un jeton portant le rôle et, pour un patient, son identifiant métier. */
    public String emettre(String identifiant, String role, Long patientId) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new HashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new HashMap<>();
        payload.put("sub", identifiant);
        payload.put("role", role);
        if (patientId != null) {
            payload.put("patientId", patientId);
        }
        payload.put("iat", now);
        payload.put("exp", now + ttlSecondes);

        String signed = B64.encodeToString(json(header).getBytes(StandardCharsets.UTF_8))
                + "."
                + B64.encodeToString(json(payload).getBytes(StandardCharsets.UTF_8));
        return signed + "." + sign(signed);
    }

    /** Vérifie signature et expiration ; renvoie {@code null} si le jeton est invalide. */
    public Claims verifier(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }
        String signed = parts[0] + "." + parts[1];
        if (!constantTimeEquals(sign(signed), parts[2])) {
            return null;
        }
        try {
            String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Map<String, Object> claims = parseJson(json);
            Object exp = claims.get("exp");
            if (exp instanceof Number n && n.longValue() < Instant.now().getEpochSecond()) {
                return null; // expiré
            }
            Object sub = claims.get("sub");
            Object role = claims.get("role");
            Long patientId = claims.get("patientId") instanceof Number n ? n.longValue() : null;
            if (sub == null || role == null) {
                return null;
            }
            return new Claims(String.valueOf(sub), String.valueOf(role), patientId);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return B64.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de signer le jeton", e);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return java.security.MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    // --- Sérialisation JSON minimale (les claims sont plats et simples) -----

    private String json(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":");
            Object v = e.getValue();
            if (v instanceof Number) {
                sb.append(v);
            } else {
                sb.append('"').append(escape(String.valueOf(v))).append('"');
            }
        }
        return sb.append('}').toString();
    }

    private Map<String, Object> parseJson(String json) {
        Map<String, Object> map = new HashMap<>();
        // Les payloads émis sont simples : "cle":valeur séparés par des virgules.
        String body = json.trim();
        if (body.startsWith("{")) body = body.substring(1);
        if (body.endsWith("}")) body = body.substring(0, body.length() - 1);
        for (String pair : body.split(",")) {
            int sep = pair.indexOf(':');
            if (sep < 0) continue;
            String brutCle = pair.substring(0, sep).trim();
            if (brutCle.length() >= 2 && brutCle.startsWith("\"") && brutCle.endsWith("\"")) {
                brutCle = brutCle.substring(1, brutCle.length() - 1);
            }
            String key = unescape(brutCle);
            String raw = pair.substring(sep + 1).trim();
            if (raw.startsWith("\"")) {
                map.put(key, unescape(raw.substring(1, raw.length() - 1)));
            } else if (raw.contains(".")) {
                map.put(key, Double.parseDouble(raw));
            } else {
                try {
                    map.put(key, Long.parseLong(raw));
                } catch (NumberFormatException ex) {
                    map.put(key, raw);
                }
            }
        }
        return map;
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    /** Claims extraits d'un jeton valide. */
    public record Claims(String identifiant, String role, Long patientId) {

        public boolean estPatient() {
            return "PATIENT".equals(role);
        }

        public boolean estSecretariat() {
            return "SECRETARIAT".equals(role);
        }
    }
}
