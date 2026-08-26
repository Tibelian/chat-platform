package com.tibelian.chat.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class JwtUtilTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef"; // 32 chars -> 256-bit

    @Test
    void parseToken_returnsSubjectAndRoles() {
        Key key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("test-user")
                .claim("roles", List.of("USER", "ADMIN"))
                .signWith(key)
                .compact();

        JwtUtil jwtUtil = new JwtUtil(SECRET);
        String username = jwtUtil.getUsername(token);
        assertThat(username).isEqualTo("test-user");

        var roles = jwtUtil.getRoles(token);
        assertThat(roles).containsExactlyInAnyOrder("USER", "ADMIN");
    }
}
