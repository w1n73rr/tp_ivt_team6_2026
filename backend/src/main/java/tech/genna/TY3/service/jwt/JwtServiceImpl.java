package tech.genna.TY3.service.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.function.Function;

@Service
@lombok.RequiredArgsConstructor
public class JwtServiceImpl implements JwtService {
    private final tech.genna.TY3.repository.RevokedSessionRepository revoked;

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    public String generateToken(UserDetails userDetails) {
        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim("uid", userDetails instanceof tech.genna.TY3.entity.User user && user.getId() != null ? user.getId().toString() : null)
                .id(java.util.UUID.randomUUID().toString())
                .claim("sv", userDetails instanceof tech.genna.TY3.entity.User user ? user.getSessionVersion() : 0L)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(getSignInKey())
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        Number version = extractClaim(token, claims -> claims.get("sv", Number.class));
        long currentVersion = userDetails instanceof tech.genna.TY3.entity.User user ? user.getSessionVersion() : 0L;
        // Tokens issued before the migration belong to version zero.
        if (userDetails instanceof tech.genna.TY3.entity.User user && user.getId() != null
                && !user.getId().toString().equals(extractClaim(token, claims -> claims.get("uid", String.class)))) {
            return false;
        }
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token)
                && (version == null ? 0L : version.longValue()) == currentVersion
                && !revoked.contains(tokenHash(token));
    }

    @org.springframework.transaction.annotation.Transactional
    public void revoke(String token, UserDetails userDetails) {
        if(!isTokenValid(token,userDetails)) throw new org.springframework.security.authentication.BadCredentialsException("Session unavailable");
        var expires=extractClaim(token,Claims::getExpiration).toInstant().atOffset(java.time.ZoneOffset.UTC);
        revoked.add(tokenHash(token),expires);
    }
    private static String tokenHash(String token) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable"); }
    }

    private boolean isTokenExpired(String token) {
        return extractClaim(token, Claims::getExpiration).before(new Date());
    }

    private <T> T extractClaim(String token, Function<Claims, T> resolver) {
        Claims claims = Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return resolver.apply(claims);
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(
                java.util.Base64.getEncoder().encodeToString(secretKey.getBytes())
        );
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
