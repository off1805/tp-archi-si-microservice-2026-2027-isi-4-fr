package fr.santeplus.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Limitation de débit en fenêtre glissante (dossier de conception §6).
 *
 * Le quota **le plus strict** est appliqué à la réservation
 * ({@code POST /api/rendez-vous}), qui est le point de contention historique
 * de l'application monolithique : 10 requêtes / 10 secondes / IP.
 *
 * L'état est en mémoire : suffisant pour le TP. En production on le placerait
 * dans un store partagé (Redis) afin qu'il soit cohérent entre les instances
 * de la passerelle.
 */
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final long FENETRE_MS = 10_000L;

    /** IP → instants des requêtes récentes. */
    private final Map<String, ConcurrentLinkedDeque<Long>> fenetres = new ConcurrentHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${gateway.rate-limit.reservation:10}")
    private int quotaReservation;

    @Value("${gateway.rate-limit.general:120}")
    private int quotaGeneral;

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        String methode = exchange.getRequest().getMethod().name();
        if (!path.startsWith("/api/")) {
            return chain.filter(exchange);
        }

        boolean estReservation = "POST".equals(methode) && path.startsWith("/api/rendez-vous");
        int quota = estReservation ? quotaReservation : quotaGeneral;
        String cible = (estReservation ? "reservation:" : "general:") + ip(exchange) + ":" + methode + path;

        long maintenant = System.currentTimeMillis();
        ConcurrentLinkedDeque<Long> historique = fenetres.computeIfAbsent(cible, k -> new ConcurrentLinkedDeque<>());
        synchronized (historique) {
            historique.addLast(maintenant);
            while (!historique.isEmpty() && historique.peekFirst() < maintenant - FENETRE_MS) {
                historique.pollFirst();
            }
            if (historique.size() > quota) {
                historique.removeLast();
                return tropDeRequetes(exchange, estReservation);
            }
        }
        return chain.filter(exchange);
    }

    private String ip(ServerWebExchange exchange) {
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        if (remote != null && remote.getAddress() != null) {
            return remote.getAddress().getHostAddress();
        }
        return "inconnu";
    }

    private Mono<Void> tropDeRequetes(ServerWebExchange exchange, boolean estReservation) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("Retry-After", "10");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", 429);
        body.put("error", "Too Many Requests");
        body.put("message", estReservation
                ? "Quota de réservation dépassé : 10 tentatives maximum toutes les 10 secondes"
                : "Trop de requêtes, veuillez réessayer dans quelques secondes");
        body.put("path", exchange.getRequest().getURI().getPath());
        byte[] bytes;
        try {
            bytes = mapper.writeValueAsBytes(body);
        } catch (Exception e) {
            bytes = "{\"status\":429}".getBytes();
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @SuppressWarnings("unused")
    private static final List<String> IGNORE = List.of();
}
