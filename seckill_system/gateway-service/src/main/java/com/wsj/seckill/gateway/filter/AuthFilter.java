package com.wsj.seckill.gateway.filter;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.gateway.auth.AuthClient;
import com.wsj.seckill.gateway.config.AuthConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关认证过滤器
 * 拦截所有请求，验证JWT令牌
 */
@Component
public class AuthFilter implements GlobalFilter, Ordered {

    private static final Logger logger = LoggerFactory.getLogger(AuthFilter.class);

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String USER_ID_HEADER = "X-User-Id";

    private final AuthClient authClient;
    private final AuthConfig authConfig;
    
    public AuthFilter(AuthClient authClient, AuthConfig authConfig) {
        this.authClient = authClient;
        this.authConfig = authConfig;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        
        if (logger.isDebugEnabled()) {
            logger.debug("Processing request: {}", path);
        }

        // 检查是否在白名单中
        if (authConfig.isWhiteList(path)) {
            return chain.filter(exchange);
        }

        // 从请求头中提取令牌
        String authHeader = request.getHeaders().getFirst(AUTH_HEADER);
        if (StringUtils.isBlank(authHeader) || !authHeader.startsWith(BEARER_PREFIX)) {
            return unauthorized(exchange, "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(BEARER_PREFIX.length());

        // 1. 检查本地缓存
        String cachedUserId = authClient.getUserIdFromCache(token);
        if (cachedUserId != null) {
            return proceedWithUserId(exchange, chain, cachedUserId);
        }

        // 2. 缓存未命中，执行异步 Dubbo 调用
        return Mono.defer(() -> {
            try {
                // Dubbo Reference 配置了 async = true
                authClient.getJwtAuthService().validateToken(token);
                java.util.concurrent.CompletableFuture<String> future = org.apache.dubbo.rpc.RpcContext.getServiceContext().getCompletableFuture();
                
                if (future == null) {
                    // 异常情况：未获取到 future，同步调用保底
                    logger.warn("Dubbo future is null, falling back to sync call for token: {}", token.substring(0, Math.min(token.length(), 10)));
                    return Mono.fromCallable(() -> authClient.getJwtAuthService().validateToken(token))
                            .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
                }

                return Mono.fromFuture(future);
            } catch (Exception e) {
                logger.error("Error triggering dubbo async call", e);
                return Mono.error(e);
            }
        }).flatMap(userId -> {
            if (userId != null) {
                authClient.putTokenCache(token, userId);
                return proceedWithUserId(exchange, chain, userId);
            } else {
                return unauthorized(exchange, "Invalid or expired token");
            }
        }).onErrorResume(e -> {
            logger.error("Auth error", e);
            return unauthorized(exchange, "Authentication service error");
        });
    }

    private Mono<Void> proceedWithUserId(ServerWebExchange exchange, GatewayFilterChain chain, String userId) {
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(USER_ID_HEADER, userId)
                .build();
        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json");
        String json = "{\"code\": 401, \"msg\": \"Unauthorized: " + message + "\"}";
        return response.writeWith(Mono.just(response.bufferFactory().wrap(json.getBytes())));
    }

    @Override
    public int getOrder() {
        // 设置过滤器优先级，确保在其他过滤器之前执行
        return -100;
    }
}