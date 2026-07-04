package com.lifeos.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Fallback endpoint for circuit-breaker routes.
 *
 * <p>Spring Cloud Gateway circuit-breaker filters forward to {@code /fallback}
 * when an upstream service is unavailable. This controller returns a consistent
 * 503 JSON body so clients always get a structured error instead of a plain 404.
 */
@RestController
public class FallbackController {

    @RequestMapping("/fallback")
    public Mono<ResponseEntity<Map<String, Object>>> fallback(ServerWebExchange exchange) {
        Map<String, Object> body = Map.of(
                "error", "SERVICE_UNAVAILABLE",
                "code", 503,
                "message", "The upstream service is temporarily unavailable. Please try again shortly."
        );
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body));
    }
}
