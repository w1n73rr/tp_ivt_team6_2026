package tech.genna.TY3.service.dashboard;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tech.genna.TY3.api.model.DashboardResponse;
import tech.genna.TY3.api.model.DashboardDay;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DashboardResponse summary(UUID owner, String timezone) {
        if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
        }
        var zone = ZoneId.of(timezone);
        var today = LocalDate.now(zone);
        var first = today.minusDays(6);
        var counts = jdbc.queryForMap("""
            SELECT
              (SELECT count(*) FROM materials WHERE user_id=? AND status='STORED') AS materials,
              (SELECT count(*) FROM quizzes WHERE user_id=?) AS quizzes,
              (SELECT coalesce(sum((summary_json::jsonb->>'questionCount')::bigint),0) FROM quizzes WHERE user_id=?) AS questions,
              (SELECT count(*) FROM attempts WHERE user_id=? AND status='COMPLETED') AS completed
            """, owner, owner, owner, owner);
        Map<LocalDate, Long> days = new HashMap<>();
        jdbc.query("""
            SELECT (completed_at AT TIME ZONE ?)::date AS day, count(*) AS completed
            FROM attempts WHERE user_id=? AND status='COMPLETED' AND completed_at>=? AND completed_at<?
            GROUP BY 1
            """, rs -> {
                days.put(rs.getObject("day", LocalDate.class), rs.getLong("completed"));
            }, timezone, owner, first.atStartOfDay(zone).toOffsetDateTime(), today.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        var activity = first.datesUntil(today.plusDays(1))
                .map(date -> new DashboardDay().date(date).completedAttempts(days.getOrDefault(date, 0L))).toList();
        return new DashboardResponse().materialCount(((Number) counts.get("materials")).longValue())
                .quizCount(((Number) counts.get("quizzes")).longValue())
                .questionCount(((Number) counts.get("questions")).longValue())
                .completedAttemptCount(((Number) counts.get("completed")).longValue())
                .timezone(timezone).activity(activity);
    }
}
