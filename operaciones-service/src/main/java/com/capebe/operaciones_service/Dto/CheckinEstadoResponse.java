package com.capebe.operaciones_service.Dto;
import com.capebe.operaciones_service.Entity.EstadoEmbarque;
import java.time.OffsetDateTime;
import java.util.UUID;
public record CheckinEstadoResponse(Long id, Long inscripcionId, Long vueloId,
        EstadoEmbarque estado, String metodoVerificacion, UUID verificadoPor,
        OffsetDateTime verificadoEn) {}
