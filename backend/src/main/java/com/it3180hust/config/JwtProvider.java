package com.it3180hust.config;

import java.util.Date;
import java.util.stream.Collectors;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

// Issues and parses HMAC-SHA256 JWT tokens for authenticated users
@Service
public class JwtProvider{
    private final SecretKey key;
    private final long expirationMs;

    public JwtProvider(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.expiration-ms:86400000}") long expirationMs) {
        if (secret == null || secret.getBytes().length < 32) {
            throw new IllegalStateException(
                "app.jwt.secret (env JWT_SECRET) must be at least 32 bytes long for HMAC-SHA256.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
        this.expirationMs = expirationMs;
    }

    public SecretKey getKey() {
        return key;
    }

    // Build signed JWT embedding user email and comma-separated roles
    public String generateToken(Authentication auth){
        @SuppressWarnings("null")
        String authorities = auth.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority)
                            .collect(Collectors.joining(","));

        return Jwts.builder()
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(new Date().getTime() + expirationMs))
                    .claim("email", auth.getName())
                    .claim("authorities", authorities)
                    .signWith(key)
                    .compact();
    }

    // Strip "Bearer " prefix and extract the email claim after signature check
    public String getEmailFromToken(String jwt){
        jwt = jwt.substring(7);

        Claims claims = Jwts.parserBuilder()
                        .setSigningKey(key)
                        .build()
                        .parseClaimsJws(jwt)
                        .getBody();

        return String.valueOf(claims.get("email"));
    }
}
