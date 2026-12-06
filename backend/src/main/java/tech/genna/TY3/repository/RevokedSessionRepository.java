package tech.genna.TY3.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.OffsetDateTime;

@Repository
@RequiredArgsConstructor
public class RevokedSessionRepository {
    private final JdbcTemplate jdbc;
    public boolean contains(String hash) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM revoked_sessions WHERE token_hash=? AND expires_at>CURRENT_TIMESTAMP)",Boolean.class,hash));
    }
    public void add(String hash, OffsetDateTime expiresAt) {
        jdbc.update("INSERT INTO revoked_sessions(token_hash,expires_at) VALUES (?,?) ON CONFLICT DO NOTHING",hash,expiresAt);
    }
}
