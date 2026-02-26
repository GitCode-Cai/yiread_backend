package com.yiread.biz.friend.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class FriendInviteTokenCodec {
    private final SecretKey secretKey;
    private final int tokenTtlHours;

    public FriendInviteTokenCodec(
            @Value("${friend.invite.signing-key}") String signingKey,
            @Value("${friend.invite.ttl-hours:168}") int tokenTtlHours
    ) {
        this.secretKey = Keys.hmacShaKeyFor(sha256(signingKey));
        this.tokenTtlHours = tokenTtlHours;
    }

    public IssuedInviteToken issue(String inviterUserId) {
        Instant now = Instant.now();
        Instant expireAt = now.plus(this.tokenTtlHours, ChronoUnit.HOURS);

        String token = Jwts.builder()
                .subject("friend-invite")
                .issuedAt(Date.from(now))
                .expiration(Date.from(expireAt))
                .claim("uid", inviterUserId)
                .signWith(this.secretKey)
                .compact();
        return new IssuedInviteToken(token, expireAt);
    }

    public String parseInviterUserIdOrThrow(String token) {
        try {
            String userId = Jwts.parser()
                    .verifyWith(this.secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .get("uid", String.class);
            if (userId == null || userId.isBlank()) {
                throw new YiReadException(ErrCodes.FRIEND_INVITE_TOKEN_INVALID);
            }
            return userId;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new YiReadException(ErrCodes.FRIEND_INVITE_TOKEN_INVALID, ex);
        }
    }

    public record IssuedInviteToken(
            String token,
            Instant expireAt
    ) {
    }

    private static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to init invite signing key", ex);
        }
    }
}
