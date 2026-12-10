package fr.santeplus.gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Émission des jetons d'accès (dossier de conception §6).
 * Deux comptes de démonstration :
 *   · secretariat / demo                  → rôle SECRETARIAT
 *   · alice.dupont@example.fr / demo      → rôle PATIENT (id 1)
 *   · karim.benali@example.fr / demo      → rôle PATIENT (id 2)
 * Le compte patient est réellement vérifié auprès du service Patients ;
 * le compte secrétariat est un compte d'administration local (démonstration).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String MOT_DE_PASSE_DEMO = "demo";

    private final TokenService tokens;
    private final WebClient.Builder webClientBuilder;

    @Value("${gateway.url:}")
    private String ignored;

    public AuthController(TokenService tokens, WebClient.Builder webClientBuilder) {
        this.tokens = tokens;
        this.webClientBuilder = webClientBuilder;
    }

    public record LoginRequest(String identifiant, String motDePasse) {}

    @PostMapping("/login")
    public Mono<ResponseEntity<Map<String, Object>>> login(@RequestBody LoginRequest req) {
        if (req == null || req.identifiant() == null || !MOT_DE_PASSE_DEMO.equals(req.motDePasse())) {
            return Mono.just(invalide("Identifiant ou mot de passe incorrect"));
        }
        String identifiant = req.identifiant().trim();

        if ("secretariat".equalsIgnoreCase(identifiant)) {
            return Mono.just(ResponseEntity.ok(ok(identifiant, "SECRETARIAT", null, "Secrétariat SantéPlus")));
        }

        return webClientBuilder.build()
                .get()
                .uri("http://patient-service/api/patients/courriel/{c}", identifiant)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .map(p -> {
                    Object statut = p.get("statut");
                    if (statut != null && "INACTIF".equals(String.valueOf(statut))) {
                        return invalide("Compte patient désactivé — contactez le secrétariat");
                    }
                    Object id = p.get("id");
                    long patientId = id instanceof Number n ? n.longValue() : 0L;
                    String nom = p.get("prenom") + " " + p.get("nom");
                    return ResponseEntity.ok(ok(identifiant, "PATIENT", patientId, nom));
                })
                .onErrorResume(e -> {
                    if (e instanceof WebClientResponseException.NotFound) {
                        return Mono.just(invalide("Identifiant ou mot de passe incorrect"));
                    }
                    return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(err(HttpStatus.SERVICE_UNAVAILABLE, "Service Patients indisponible")));
                });
    }

    /** Retour les claims du jeton présent dans l'en-tête Authorization. */
    @GetMapping("/me")
    public Mono<ResponseEntity<Map<String, Object>>> me(
            @org.springframework.web.bind.annotation.RequestHeader(value = "Authorization", required = false)
            String authorization) {
        String raw = authorization == null ? "" : authorization.replaceFirst("(?i)^Bearer\\s+", "");
        TokenService.Claims claims = tokens.verifier(raw);
        if (claims == null) {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(err(HttpStatus.UNAUTHORIZED, "Jeton absent ou expiré")));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("identifiant", claims.identifiant());
        body.put("role", claims.role());
        body.put("patientId", claims.patientId());
        return Mono.just(ResponseEntity.ok(body));
    }

    private Map<String, Object> ok(String identifiant, String role, Long patientId, String nom) {
        String token = tokens.emettre(identifiant, role, patientId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", token);
        body.put("role", role);
        body.put("patientId", patientId);
        body.put("nom", nom);
        body.put("expire", Instant.now().plusSeconds(3600).toString());
        return body;
    }

    private ResponseEntity<Map<String, Object>> invalide(String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(err(HttpStatus.UNAUTHORIZED, message));
    }

    private Map<String, Object> err(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", "/api/auth/login");
        return body;
    }
}
