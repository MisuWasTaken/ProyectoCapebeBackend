package com.capebe.operaciones_service.Dto;
import java.time.OffsetDateTime;
public record CodigoQrResponse(String codigo, Long inscripcionId, Long vueloId, OffsetDateTime expiraEn) {}
