package com.capebe.operaciones_service.Service;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.sql.PreparedStatement;

@Component
public class BloqueoCheckin {
    private final JdbcTemplate jdbc;
    public BloqueoCheckin(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Evita dobles validaciones o marcar una ausencia al mismo tiempo. */
    public void bloquear(Long inscripcionId) {
        jdbc.execute((ConnectionCallback<Void>) conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                ps.setLong(1, Math.addExact(9_000_000_000L, inscripcionId));
                ps.execute();
            }
            return null;
        });
    }
}
