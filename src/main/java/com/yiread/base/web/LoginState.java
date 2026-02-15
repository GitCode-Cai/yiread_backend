package com.yiread.base.web;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Slf4j
public record LoginState(
        String userId
) {
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final Duration ACCESS_TOKEN_TTL = Duration.ofDays(90);
    // TODO replace with env/config secret in production.
    private static final String JWT_SECRET = "Z5fYp2N7qL9VxC8B6D4HkEwA0M3rJt1UoSgFQeIYcP+R";
    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));

    public static String buildLoginToken(String userId) {
        return buildToken(userId);
    }

    public static LoginState parseLoginToken(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }

        Claims claims = parseClaimsOrThrow(token);
        if (claims == null) {
            return null;
        }

        String tokenType = claims.get("typ", String.class);
        if (!TOKEN_TYPE_ACCESS.equals(tokenType)) {
            log.warn("Unexpected token type for access token: {}", tokenType);
            return null;
        }
        return new LoginState(claims.getSubject());
    }

    private static String buildToken(String userId) {
        Instant now = Instant.now();
        try {
            return Jwts.builder()
                    .subject(userId)
                    .claim("typ", LoginState.TOKEN_TYPE_ACCESS)
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(LoginState.ACCESS_TOKEN_TTL)))
                    .signWith(SIGNING_KEY)
                    .compact();
        } catch (JwtException ex) {
            log.error("Failed to build JWT token", ex);
            throw new YiReadException(ErrCodes.USER_NOT_LOGIN);
        }
    }

    private static Claims parseClaimsOrThrow(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(SIGNING_KEY)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException ex) {
            log.info("Login token expired {} {}", token, ex.getMessage()); // 登录态过期，正常情况，不需要打堆栈
            return null;
        } catch (Exception ex) {
            log.warn("Invalid login token: {}", token, ex); // 登录态无效，可能是被刷了，先把堆栈打出来看看
            return null;
        }
    }
}