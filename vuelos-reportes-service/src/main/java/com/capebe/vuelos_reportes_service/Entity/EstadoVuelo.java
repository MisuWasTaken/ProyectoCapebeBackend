package com.capebe.vuelos_reportes_service.Entity;

import java.time.LocalDateTime;

public enum EstadoVuelo {
    DISPONIBLE,
    CERRADO,
    FINALIZADO,
    CANCELADO;

    public EstadoVuelo segunHorario(LocalDateTime inicio, LocalDateTime ahora) {
        if (this == CANCELADO || this == FINALIZADO) {
            return this;
        }
        if (!ahora.isBefore(inicio.plusHours(1))) {
            return FINALIZADO;
        }
        if (this == DISPONIBLE && !ahora.isBefore(inicio)) {
            return CERRADO;
        }
        return this;
    }
}