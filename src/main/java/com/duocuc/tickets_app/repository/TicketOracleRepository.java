package com.duocuc.tickets_app.repository;

import com.duocuc.tickets_app.model.TicketMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.io.StringReader;

@Repository
public class TicketOracleRepository {

    private final JdbcTemplate jdbcTemplate;

    public TicketOracleRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int guardar(TicketMessage ticket) {

        String sql = """
                INSERT INTO TICKETS_PROCESADOS (
                    EVENTO_ID,
                    USUARIO_ID,
                    NOMBRE_ARCHIVO,
                    KEY_S3,
                    CONTENIDO,
                    OPERACION,
                    ESTADO
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        return jdbcTemplate.update(sql, ps -> {
            ps.setString(1, ticket.eventoId());
            ps.setString(2, ticket.usuarioId());
            ps.setString(3, ticket.nombreArchivo());
            ps.setString(4, ticket.keyS3());

            if (ticket.contenido() != null) {
                ps.setClob(5, new StringReader(ticket.contenido()));
            } else {
                ps.setNull(5, java.sql.Types.CLOB);
            }

            ps.setString(6, ticket.operacion());
            ps.setString(7, ticket.estado());
        });
    }
}
