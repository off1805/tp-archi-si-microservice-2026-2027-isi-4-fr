package fr.santeplus.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.santeplus.gateway.security.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Filtre d'authentification global de la passerelle (dossier de conception §6).
 *
 * · Toute requête {@code /api/**} doit porter {@code Authorization: Bearer <jwt>}.
 * · Les chemins publics (connexion, ressources de l'interface, actuator) sont exemptés.
 * · Les en-têtes {@code X-Role} / {@code X-Patient-Id} fournis par le client sont
 *   **supprimés** puis réécrits depuis le jeton : ils ne peuvent pas être forgés.
 * · Isolation du patient : un jeton de rôle PATIENT ne peut consulter que
 *   **ses propres** rendez-vous et son propre tableau de bord (403 sinon).
 */
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> CHEMINS_PUBLICS = List.of("/api/auth/", "/error");

    private final TokenService tokens;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${security.jwt.header-prefix:Bearer }")
    private String prefix;

    public AuthGlobalFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // Pré-vol CORS, chemins hors API (actuator) et points d'exemption.
        if (request.getMethod() == org.springframework.http.HttpMethod.OPTIONS
                || !path.startsWith("/api/") || estPublic(path)) {
            // On retire quand même les en-têtes d'identité envoyés par le client.
            return chain.filter(exchange.mutate().request(r -> r.headers(h -> {
                h.remove("X-Role");
                h.remove("X-Patient-Id");
            })).build());
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        String brut = authorization == null ? "" : authorization.replaceFirst("(?i)^" + prefix, "");
        TokenService.Claims claims = tokens.verifier(brut);
        if (claims == null) {
            return refus(exchange, HttpStatus.UNAUTHORIZED, "Jeton absent, invalide ou expiré");
        }

        // --- Isolation du patient -----------------------------------------
        String role = claims.role();
        if (claims.estPatient()) {
            Long patientId = claims.patientId();
            String refus = controlerAccesPatient(path, request.getURI().getRawQuery(), patientId, request.getMethod().name());
            if (refus != null) {
                return refus(exchange, HttpStatus.FORBIDDEN, refus);
            }
        } else if (!claims.estSecretariat()) {
            return refus(exchange, HttpStatus.FORBIDDEN, "Rôle non autorisé");
        }

        // Réécriture des paramètres pour un patient : il ne peut cibler que le sien.
        String query = request.getURI().getRawQuery();
        if (claims.estPatient() && query != null && query.contains("patientId=")) {
            query = query.replaceAll("patientId=\\d+", "patientId=" + claims.patientId());
        }

        final String queryFinale = query;
        final Long pid = claims.patientId();

        return chain.filter(exchange.mutate().request(builder -> {
            builder.headers(h -> {
                h.remove(HttpHeaders.AUTHORIZATION);
                h.remove("X-Role");
                h.remove("X-Patient-Id");
                h.set("X-Role", role);
                if (pid != null) {
                    h.set("X-Patient-Id", String.valueOf(pid));
                }
            });
            if (queryFinale != null) {
                java.net.URI ancienne = request.getURI();
                String scheme = ancienne.getScheme() != null ? ancienne.getScheme() : "http";
                String host = ancienne.getHost() != null ? ancienne.getHost() : "";
                int port = ancienne.getPort();
                String rebuilt = scheme + "://" + host
                        + (port > 0 ? ":" + port : "")
                        + ancienne.getPath() + "?" + queryFinale;
                builder.uri(java.net.URI.create(rebuilt));
            }
        }).build());
    }

    /**
     * Renvoie un message de refus si le patient tente d'accéder à une ressource
     * qui n'est pas la sienne, {@code null} sinon.
     */
    private String controlerAccesPatient(String path, String query, Long patientId, String methode) {
        boolean lecture = "GET".equals(methode);
        // Fiches administratives : uniquement la sienne, en lecture seule.
        if (path.startsWith("/api/patients")) {
            if (!lecture) {
                return "Un patient ne peut pas modifier les fiches administratives";
            }
            if (!path.equals("/api/patients/" + patientId)) {
                return "Accès refusé : vous ne pouvez consulter que votre propre fiche";
            }
        }
        // Praticiens et créneaux : consultation seulement.
        if ((path.startsWith("/api/praticiens") || path.startsWith("/api/creneaux")) && !lecture) {
            return "Un patient ne peut pas modifier les praticiens ni les créneaux";
        }
        // Tableau de bord : uniquement le sien.
        if (path.startsWith("/api/tableau-de-bord/patients/")) {
            String reste = path.substring("/api/tableau-de-bord/patients/".length());
            String id = reste.contains("/") ? reste.substring(0, reste.indexOf('/')) : reste;
            if (!String.valueOf(patientId).equals(id)) {
                return "Accès refusé : vous ne pouvez consulter que votre propre tableau de bord";
            }
        }
        // Le journal des notifications est réservé au secrétariat.
        if (path.startsWith("/api/notifications")) {
            return "Ressource réservée au secrétariat";
        }
        // Rendez-vous : l'appartenance (lecture, réservation, annulation) est vérifiée
        // par rendezvous-service à partir des en-têtes X-Role / X-Patient-Id posés ici.
        return null;
    }

    private boolean estPublic(String path) {
        return CHEMINS_PUBLICS.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> refus(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", exchange.getRequest().getURI().getPath());
        byte[] bytes;
        try {
            bytes = mapper.writeValueAsBytes(body);
        } catch (Exception e) {
            bytes = ("{\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
