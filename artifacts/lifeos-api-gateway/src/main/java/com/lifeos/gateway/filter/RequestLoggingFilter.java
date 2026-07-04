package com.lifeos.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * GlobalFilter that logs every gateway request with:
 * <ul>
 *   <li>HTTP method and path</li>
 *   <li>Matched upstream route / service</li>
 *   <li>Response status code</li>
 *   <li>End-to-end latency in ms</li>
 * </ul>
 *
 * <p>A {@code correlationId} (UUID) is generated per request and attached to each
 * log line via MDC. The same ID is forwarded to downstream services as
 * {@code X-Correlation-Id} so traces can be joined across the system.
 *
 * <p>Note: Because Spring Cloud Gateway runs on Project Reactor / Netty, MDC values
 * are set for the duration of the synchronous subscriber call only. They are emitted
 * on the log line via explicit inclusion in the message to remain reliable even with
 * thread-switching operators.
 */
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    private static final String ATTR_START_TIME = "REQUEST_START_TIME";
    private static final String HEADER_CORRELATION_ID = "X-Correlation-Id";
    private static final String MDC_KEY = "correlationId";

    @Override
    public int getOrder() {
        // Run after JwtAuthenticationFilter (HIGHEST_PRECEDENCE + 1) so that
        // aborted 401 responses are still counted in the log.
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String correlationId = resolveCorrelationId(exchange.getRequest());
        exchange.getAttributes().put(ATTR_START_TIME, System.currentTimeMillis());

        // Forward correlation ID downstream
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(HEADER_CORRELATION_ID, correlationId)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();

        return chain.filter(mutatedExchange)
                .doFinally(signalType -> logRequest(mutatedExchange, correlationId));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String resolveCorrelationId(ServerHttpRequest request) {
        String existing = request.getHeaders().getFirst(HEADER_CORRELATION_ID);
        return (existing != null && !existing.isBlank()) ? existing : UUID.randomUUID().toString();
    }

    private void logRequest(ServerWebExchange exchange, String correlationId) {
        try {
            MDC.put(MDC_KEY, correlationId);

            ServerHttpRequest request = exchange.getRequest();
            ServerHttpResponse response = exchange.getResponse();

            String method = request.getMethod().name();
            String path = request.getPath().value();
            String upstreamService = resolveUpstreamService(exchange);

            long startTime = exchange.getAttribute(ATTR_START_TIME) != null
                    ? (long) exchange.getAttribute(ATTR_START_TIME)
                    : System.currentTimeMillis();
            long latencyMs = System.currentTimeMillis() - startTime;

            int statusCode = response.getStatusCode() != null
                    ? response.getStatusCode().value()
                    : 0;

            log.info("correlationId={} method={} path={} upstream={} status={} latencyMs={}",
                    correlationId, method, path, upstreamService, statusCode, latencyMs);

        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    /**
     * Resolves the matched Spring Cloud Gateway route ID (typically the service name)
     * from exchange attributes, falling back to "unknown" if routing failed.
     */
    private String resolveUpstreamService(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route != null ? route.getId() : "unknown";
    }
}
