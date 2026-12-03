package com.g1.apigateway.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.reactivestreams.Publisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Gives a uniform JSON body ({@link ErrorResponse}) to error responses that the gateway completes
 * <em>without</em> a body: 401 from the security filters (missing/invalid token), 429 from the
 * rate limiter, 403 from a refused CORS preflight, etc. Status and headers set by those components
 * ({@code WWW-Authenticate}, {@code X-RateLimit-*}, …) are kept.
 * <p>
 * Never touches a response that already has a body: errors returned by downstream services and
 * errors rendered by the gateway's error handler or fallback pass through unchanged.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class UniformErrorBodyWebFilter implements WebFilter {

    private final ObjectMapper objectMapper;

    public UniformErrorBodyWebFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ErrorBodyResponse response = new ErrorBodyResponse(exchange.getResponse(), exchange);
        return chain.filter(exchange.mutate().response(response).build());
    }

    private final class ErrorBodyResponse extends ServerHttpResponseDecorator {

        private final ServerWebExchange exchange;
        private volatile boolean bodyWritten;

        ErrorBodyResponse(ServerHttpResponse delegate, ServerWebExchange exchange) {
            super(delegate);
            this.exchange = exchange;
        }

        @Override
        public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
            bodyWritten = true;
            return super.writeWith(body);
        }

        @Override
        public Mono<Void> writeAndFlushWith(Publisher<? extends Publisher<? extends DataBuffer>> body) {
            bodyWritten = true;
            return super.writeAndFlushWith(body);
        }

        @Override
        public Mono<Void> setComplete() {
            HttpStatusCode status = getStatusCode();
            if (bodyWritten || status == null || !status.isError() || isCommitted()
                    || HttpMethod.HEAD.equals(exchange.getRequest().getMethod())) {
                return super.setComplete();
            }
            bodyWritten = true;
            byte[] json;
            try {
                json = objectMapper.writeValueAsBytes(GatewayErrors.forStatus(status, exchange));
            } catch (JsonProcessingException e) {
                return super.setComplete();
            }
            getHeaders().setContentType(MediaType.APPLICATION_JSON);
            getHeaders().setContentLength(json.length);
            return super.writeWith(Mono.just(bufferFactory().wrap(json)));
        }
    }
}
