package com.capebe.operaciones_service.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "tokens_checkin", schema = "operaciones", indexes = {
        @Index(name = "idx_token_checkin_vuelo", columnList = "vuelo_id")
})
public class TokenCheckin {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inscripcion_id", nullable = false, unique = true)
    private Long inscripcionId;

    @Column(name = "vuelo_id", nullable = false)
    private Long vueloId;

    @Column(name = "usuario_auth_id", nullable = false)
    private UUID usuarioAuthId;

    /** Unicamente el SHA-256 del codigo, nunca el QR sin cifrar. */
    @Column(name = "huella_token", nullable = false, unique = true, length = 64)
    private String huellaToken;

    @Column(name = "emitido_en", nullable = false)
    private OffsetDateTime emitidoEn;

    @Column(name = "expira_en", nullable = false)
    private OffsetDateTime expiraEn;

    @Column(name = "utilizado_en")
    private OffsetDateTime utilizadoEn;
}
