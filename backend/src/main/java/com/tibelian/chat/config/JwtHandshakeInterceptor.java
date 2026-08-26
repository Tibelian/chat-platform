package com.tibelian.chat.config;

import com.tibelian.chat.security.JwtUtil;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Handshake interceptor that validates a JWT token from the "Authorization" header
 * or "token" query param and places an authenticated Principal (UsernamePasswordAuthenticationToken)
 * into the WebSocket session attributes using JwtUtil. Authorities are mapped from token claims.
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtUtil jwtUtil;

    public JwtHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest request,
                                   @NonNull ServerHttpResponse response,
                                   @NonNull WebSocketHandler wsHandler,
                                   @NonNull Map<String, Object> attributes) throws Exception {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            var servlet = servletRequest.getServletRequest();
            String authHeader = servlet.getHeader("Authorization");
            String token = null;
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
            if (token == null) {
                token = servlet.getParameter("token");
            }

            if (token != null && !token.isBlank()) {
                try {
                    String username = jwtUtil.getUsername(token);
                    if (username != null && !username.isBlank()) {
                        List<String> roles = jwtUtil.getRoles(token);
                        List<GrantedAuthority> authorities = new ArrayList<>();
                        if (roles != null && !roles.isEmpty()) {
                            authorities = roles.stream()
                                    .map(r -> new SimpleGrantedAuthority(r.startsWith("ROLE_") ? r : "ROLE_" + r))
                                    .collect(Collectors.toList());
                        }
                        UsernamePasswordAuthenticationToken auth =
                                new UsernamePasswordAuthenticationToken(username, null, authorities);
                        attributes.put("principal", auth);
                        return true;
                    }
                } catch (Exception ex) {
                    // invalid token -> reject handshake
                    return false;
                }
            }
        }
        // Reject handshake if no valid token found
        return false;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest request,
                               @NonNull ServerHttpResponse response,
                               @NonNull WebSocketHandler wsHandler,
                               Exception exception) {
        // no-op
    }
}
