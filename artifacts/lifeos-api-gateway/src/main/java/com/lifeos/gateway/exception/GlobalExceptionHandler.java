package com.lifeos.gateway.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Global exception handler for the reactive gateway.
 *
 * <p>Catches all unhandled exceptions and renders a consistent JSON response:
 * <pre>
 * { "error": "...", "code": 4xx/5xx, "message": "..." }
 * </pre>
 *
 * <p>Decorated with {@code @Order(-1)} so it takes priority over Spring Boot's
 * default {@code DefaultErrorWebExceptionHandler}.
 */
@Component
@Order(-1)
public class GlobalExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();

        HttpStatus status;
        String errorCode;
        String message;

        if (ex instanceof ResponseStatusException rse) {
            status = HttpStatus.resolve(rse.getStatusCode().value());
            if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
            message = rse.getReason() != null ? rse.getReason() : rse.getMessage();
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            message = "An unexpected error occurred";
        }

        errorCode = toErrorCode(status);

        // Log 5xx as errors, 4xx as warnings
        if (status.is5xxServerError()) {
            log.error("Gateway error status={} path={} error={}",
                    status.value(),
                    exchange.getRequest().getPath().value(),
                    ex.getMessage(), ex);
        } else {
            log.warn("Gateway client error status={} path={} error={}",
                    status.value(),
                    exchange.getRequest().getPath().value(),
                    ex.getMessage());
        }

        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = buildJson(errorCode, status.value(), sanitize(message));
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));

        return response.writeWith(Mono.just(buffer));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String toErrorCode(HttpStatus status) {
        return switch (status) {
            case UNAUTHORIZED       -> "UNAUTHORIZED";
            case FORBIDDEN          -> "FORBIDDEN";
            case NOT_FOUND          -> "NOT_FOUND";
            case BAD_REQUEST        -> "BAD_REQUEST";
            case TOO_MANY_REQUESTS  -> "TOO_MANY_REQUESTS";
            case SERVICE_UNAVAILABLE-> "SERVICE_UNAVAILABLE";
            default                 -> status.is5xxServerError() ? "INTERNAL_SERVER_ERROR" : "ERROR";
        };
    }

    /** Prevent raw exception internals leaking to clients in 5xx responses. */
    private String sanitize(String message) {
        return message != null ? message.replace("\"", "'") : "An unexpected error occurred";
    }

    private String buildJson(String error, int code, String message) {
        return String.format(
                "{\"error\":\"%s\",\"code\":%d,\"message\":\"%s\"}",
                error, code, message
        );
    }
}
