package com.tibelian.chat.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
public class JwtUtil {

    private final Key signingKey;

    public JwtUtil(@Value("${jwt.secret:default-secret-key-should-be-overridden}") String secret) {
        // Expect a sufficiently long secret; in production use a strong random secret or RSA keys
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public Jws<Claims> parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token);
    }

    public String getUsername(String token) {
        Jws<Claims> jws = parseToken(token);
        return jws.getBody().getSubject();
    }

    /**
     * Extract role/authority strings from common claim names.
     * Supports: roles (List), authorities (List), scope (space-separated String), scp (List)
     */
    public List<String> getRoles(String token) {
        Jws<Claims> jws = parseToken(token);
        Claims body = jws.getBody();
        List<String> roles = new ArrayList<>();

        Object rolesClaim = body.get("roles");
        if (rolesClaim instanceof Collection<?>) {
            for (Object o : (Collection<?>) rolesClaim) {
                roles.add(String.valueOf(o));
            }
            return roles;
        }

        Object authClaim = body.get("authorities");
        if (authClaim instanceof Collection<?>) {
            for (Object o : (Collection<?>) authClaim) {
                roles.add(String.valueOf(o));
            }
            return roles;
        }

        Object scp = body.get("scp");
        if (scp instanceof Collection<?>) {
            for (Object o : (Collection<?>) scp) {
                roles.add(String.valueOf(o));
            }
            return roles;
        }

        Object scope = body.get("scope");
        if (scope instanceof String) {
            String[] parts = ((String) scope).split(" ");
            for (String p : parts) if (!p.isBlank()) roles.add(p);
            return roles;
        }

        // fallback: check common custom claim names
        Object custom = body.get("role");
        if (custom != null) {
            if (custom instanceof Collection<?>) {
                for (Object o : (Collection<?>) custom) roles.add(String.valueOf(o));
            } else {
                roles.add(String.valueOf(custom));
            }
        }

        return roles;
    }
}
