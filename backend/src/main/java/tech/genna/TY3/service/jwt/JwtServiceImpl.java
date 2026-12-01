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
public class JwtServiceImpl implements JwtService {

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
                && (version == null ? 0L : version.longValue()) == currentVersion;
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
