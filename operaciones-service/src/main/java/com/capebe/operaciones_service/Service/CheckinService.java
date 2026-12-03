package com.capebe.operaciones_service.Service;

import com.capebe.operaciones_service.Dto.*;
import com.capebe.operaciones_service.Entity.*;
import com.capebe.operaciones_service.Repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class CheckinService {
    private static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration DURACION_QR = Duration.ofSeconds(60);

    private final ConsultaInscripcion inscripciones;
    private final ConsultaVueloCheckin vuelos;
    private final TokenCheckinRepository tokens;
    private final EmbarqueRepository embarques;
    private final BloqueoCheckin bloqueo;

    public CheckinService(ConsultaInscripcion inscripciones, ConsultaVueloCheckin vuelos,
                          TokenCheckinRepository tokens, EmbarqueRepository embarques,
                          BloqueoCheckin bloqueo) {
        this.inscripciones = inscripciones;
        this.vuelos = vuelos;
        this.tokens = tokens;
        this.embarques = embarques;
        this.bloqueo = bloqueo;
    }

    @Transactional
    public CodigoQrResponse generarQr(Long inscripcionId, UUID usuarioAuthId, String email) {
        exigirId(inscripcionId);
        // No aceptar el ID de otro usuario aunque el QR sea temporal.
        var inscripcion = inscripciones.obtenerMisInscripciones(email).stream()
                .filter(i -> inscripcionId.equals(i.id()) && usuarioAuthId.equals(i.usuarioAuthId()))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "La inscripcion no pertenece a tu cuenta."));
        var vuelo = vuelos.obtener(inscripcion.vueloId());
        exigirVentanaQr(vuelo);

        bloqueo.bloquear(inscripcionId);
        embarques.findByVueloIdAndInscripcionId(inscripcion.vueloId(), inscripcionId)
                .ifPresent(e -> {
                    if (e.getEstado() != EstadoEmbarque.PENDIENTE) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "Esta inscripcion ya tiene asistencia o ausencia registrada.");
                    }
                });

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String codigo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);

        TokenCheckin token = tokens.findByInscripcionId(inscripcionId).orElseGet(TokenCheckin::new);
        token.setInscripcionId(inscripcionId);
        token.setVueloId(inscripcion.vueloId());
        token.setUsuarioAuthId(usuarioAuthId);
        token.setHuellaToken(huella(codigo));
        token.setEmitidoEn(ahora);
        token.setExpiraEn(ahora.plus(DURACION_QR));
        token.setUtilizadoEn(null);
        tokens.saveAndFlush(token);
        return new CodigoQrResponse(codigo, inscripcionId, inscripcion.vueloId(), token.getExpiraEn());
    }

    @Transactional
    public CheckinEstadoResponse validarQr(String codigo, UUID administradorId) {
        if (codigo == null || !codigo.matches("[A-Za-z0-9_-]{43}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El formato del QR no es valido.");
        }
        String hash = huella(codigo);
        TokenCheckin token = tokens.findByHuellaToken(hash).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.CONFLICT, "QR desconocido o reemplazado."));
        bloqueo.bloquear(token.getInscripcionId());
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        // Una actualizacion SQL atomica protege el codigo contra dos validaciones simultaneas.
        if (tokens.consumir(hash, ahora) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "QR utilizado, vencido o reemplazado.");
        }
        var inscripcion = inscripciones.obtenerPorId(token.getInscripcionId());
        if (!inscripcion.vueloId().equals(token.getVueloId()) ||
                !token.getUsuarioAuthId().equals(inscripcion.usuarioAuthId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La inscripcion del QR ya no es valida.");
        }
        exigirVentanaQr(vuelos.obtener(token.getVueloId()));
        Embarque embarque = embarques.findByVueloIdAndInscripcionId(token.getVueloId(),
                token.getInscripcionId()).orElseGet(Embarque::new);
        if (embarque.getEstado() != null && embarque.getEstado() != EstadoEmbarque.PENDIENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe asistencia o ausencia registrada.");
        }
        embarque.setVueloId(token.getVueloId());
        embarque.setInscripcionId(token.getInscripcionId());
        embarque.setEstado(EstadoEmbarque.EMBARCADO);
        embarque.setMetodoVerificacion("QR");
        embarque.setVerificadoPor(administradorId);
        embarque.setVerificadoEn(ahora);
        return convertir(embarques.saveAndFlush(embarque));
    }

    @Transactional
    public CheckinEstadoResponse marcarNoAsistio(Long inscripcionId, UUID administradorId) {
        exigirId(inscripcionId);
        bloqueo.bloquear(inscripcionId);
        var inscripcion = inscripciones.obtenerPorId(inscripcionId);
        var vuelo = vuelos.obtener(inscripcion.vueloId());
        LocalDateTime inicio = LocalDateTime.of(vuelo.fecha(), vuelo.hora());
        LocalDateTime ahoraChile = LocalDateTime.now(ZONA_CHILE);
        // El administrador solamente registra ausencias al terminar la ventana de acceso.
        if (ahoraChile.isBefore(inicio.plusHours(1))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede marcar ausencia antes de finalizar el check-in (1 hora despues del inicio).");
        }
        Embarque embarque = embarques.findByVueloIdAndInscripcionId(inscripcion.vueloId(),
                inscripcionId).orElseGet(Embarque::new);
        if (embarque.getEstado() == EstadoEmbarque.EMBARCADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un pasajero con QR verificado no puede marcarse como ausente.");
        }
        if (embarque.getEstado() == EstadoEmbarque.NO_EMBARCADO) return convertir(embarque);
        embarque.setVueloId(inscripcion.vueloId());
        embarque.setInscripcionId(inscripcionId);
        embarque.setEstado(EstadoEmbarque.NO_EMBARCADO);
        embarque.setMetodoVerificacion("AUSENCIA_ADMIN");
        embarque.setVerificadoPor(administradorId);
        embarque.setVerificadoEn(OffsetDateTime.now(ZoneOffset.UTC));
        return convertir(embarques.saveAndFlush(embarque));
    }

    @Transactional(readOnly = true)
    public List<CheckinEstadoResponse> estadosVuelo(Long vueloId) {
        exigirId(vueloId);
        return embarques.findByVueloId(vueloId).stream().map(this::convertir).toList();
    }

    private void exigirVentanaQr(ConsultaVueloCheckin.VueloDatos vuelo) {
        if ("CANCELADO".equals(vuelo.estado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El vuelo esta cancelado.");
        }
        LocalDateTime inicio = LocalDateTime.of(vuelo.fecha(), vuelo.hora());
        LocalDateTime ahora = LocalDateTime.now(ZONA_CHILE);
        if (ahora.isBefore(inicio.minusHours(2)) || !ahora.isBefore(inicio.plusHours(1))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "QR disponible desde 2 horas antes hasta 1 hora despues del inicio del vuelo.");
        }
    }

    private void exigirId(Long id) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ID no valido.");
        }
    }

    private String huella(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no esta disponible.", e);
        }
    }

    private CheckinEstadoResponse convertir(Embarque e) {
        return new CheckinEstadoResponse(e.getId(), e.getInscripcionId(), e.getVueloId(),
                e.getEstado(), e.getMetodoVerificacion(), e.getVerificadoPor(), e.getVerificadoEn());
    }
}
