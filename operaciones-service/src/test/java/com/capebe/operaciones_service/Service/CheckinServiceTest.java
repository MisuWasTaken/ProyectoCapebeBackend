package com.capebe.operaciones_service.Service;

import com.capebe.operaciones_service.Entity.*;
import com.capebe.operaciones_service.Repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CheckinServiceTest {
    @Mock ConsultaInscripcion inscripciones;
    @Mock ConsultaVueloCheckin vuelos;
    @Mock TokenCheckinRepository tokens;
    @Mock EmbarqueRepository embarques;
    @Mock BloqueoCheckin bloqueo;
    @InjectMocks CheckinService servicio;

    private final UUID invitado = UUID.randomUUID();
    private final UUID administrador = UUID.randomUUID();
    private final Long inscripcionId = 101L;
    private final Long vueloId = 21L;

    @Test
    void generarQrParaSuPropiaInscripcion() {
        when(inscripciones.obtenerMisInscripciones("prueba@ejemplo.cl"))
                .thenReturn(List.of(new ConsultaInscripcion.InscripcionDatos(inscripcionId, vueloId, invitado)));
        when(vuelos.obtener(vueloId)).thenReturn(vueloDentroDeVentana());
        when(tokens.findByInscripcionId(inscripcionId)).thenReturn(Optional.empty());
        when(tokens.saveAndFlush(any(TokenCheckin.class))).thenAnswer(inv -> inv.getArgument(0));

        var respuesta = servicio.generarQr(inscripcionId, invitado, "prueba@ejemplo.cl");
        assertEquals(inscripcionId, respuesta.inscripcionId());
        assertEquals(vueloId, respuesta.vueloId());
        assertEquals(43, respuesta.codigo().length());
        verify(tokens).saveAndFlush(argThat(t -> t.getHuellaToken().length() == 64 &&
                !t.getHuellaToken().equals(respuesta.codigo()) && t.getUtilizadoEn() == null));
    }

    @Test
    void noGenerarQrDeOtraPersona() {
        when(inscripciones.obtenerMisInscripciones("prueba@ejemplo.cl"))
                .thenReturn(List.of(new ConsultaInscripcion.InscripcionDatos(inscripcionId, vueloId, UUID.randomUUID())));
        assertThrows(ResponseStatusException.class, () ->
                servicio.generarQr(inscripcionId, invitado, "prueba@ejemplo.cl"));
        verifyNoInteractions(tokens, embarques, bloqueo);
    }

    @Test
    void validarQrDeUnaSolaVez() {
        var token = new TokenCheckin();
        token.setInscripcionId(inscripcionId);
        token.setVueloId(vueloId);
        token.setUsuarioAuthId(invitado);
        String codigo = "a".repeat(43);
        when(tokens.findByHuellaToken(anyString())).thenReturn(Optional.of(token));
        when(tokens.consumir(anyString(), any(OffsetDateTime.class))).thenReturn(1);
        when(inscripciones.obtenerPorId(inscripcionId))
                .thenReturn(new ConsultaInscripcion.InscripcionDatos(inscripcionId, vueloId, invitado));
        when(vuelos.obtener(vueloId)).thenReturn(vueloDentroDeVentana());
        when(embarques.findByVueloIdAndInscripcionId(vueloId, inscripcionId)).thenReturn(Optional.empty());
        when(embarques.saveAndFlush(any(Embarque.class))).thenAnswer(inv -> inv.getArgument(0));

        var resultado = servicio.validarQr(codigo, administrador);
        assertEquals(EstadoEmbarque.EMBARCADO, resultado.estado());
        assertEquals("QR", resultado.metodoVerificacion());
        assertEquals(administrador, resultado.verificadoPor());
    }

    @Test
    void rechazarSegundoUsoDelMismoQr() {
        var token = new TokenCheckin();
        token.setInscripcionId(inscripcionId);
        when(tokens.findByHuellaToken(anyString())).thenReturn(Optional.of(token));
        when(tokens.consumir(anyString(), any(OffsetDateTime.class))).thenReturn(0);
        assertThrows(ResponseStatusException.class,
                () -> servicio.validarQr("a".repeat(43), administrador));
        verifyNoInteractions(embarques);
    }

    @Test
    void marcarAusenciaTrasElVuelo() {
        when(inscripciones.obtenerPorId(inscripcionId))
                .thenReturn(new ConsultaInscripcion.InscripcionDatos(inscripcionId, vueloId, invitado));
        when(vuelos.obtener(vueloId)).thenReturn(new ConsultaVueloCheckin.VueloDatos(
                vueloId, LocalDate.now(ZoneId.of("America/Santiago")).minusDays(2),
                LocalTime.of(10,0), "FINALIZADO"));
        when(embarques.findByVueloIdAndInscripcionId(vueloId, inscripcionId))
                .thenReturn(Optional.empty());
        when(embarques.saveAndFlush(any(Embarque.class))).thenAnswer(inv -> inv.getArgument(0));
        var respuesta = servicio.marcarNoAsistio(inscripcionId, administrador);
        assertEquals(EstadoEmbarque.NO_EMBARCADO, respuesta.estado());
        assertEquals("AUSENCIA_ADMIN", respuesta.metodoVerificacion());
    }

    private ConsultaVueloCheckin.VueloDatos vueloDentroDeVentana() {
        LocalDateTime fecha = LocalDateTime.now(ZoneId.of("America/Santiago")).plusMinutes(30);
        return new ConsultaVueloCheckin.VueloDatos(vueloId, fecha.toLocalDate(),
                fecha.toLocalTime(), "DISPONIBLE");
    }
}
