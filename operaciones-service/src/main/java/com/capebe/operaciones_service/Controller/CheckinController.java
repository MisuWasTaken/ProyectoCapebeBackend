package com.capebe.operaciones_service.Controller;

import com.capebe.operaciones_service.Dto.*;
import com.capebe.operaciones_service.Service.CheckinService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/checkin")
public class CheckinController {
    private final CheckinService service;
    public CheckinController(CheckinService service) { this.service = service; }

    @PostMapping("/qr/{inscripcionId}")
    public CodigoQrResponse generar(@PathVariable Long inscripcionId, HttpServletRequest request) {
        return service.generarQr(inscripcionId, identidad(request), correo(request));
    }

    @PostMapping("/validar")
    public CheckinEstadoResponse validar(@Valid @RequestBody ValidarQrRequest datos,
                                        HttpServletRequest request) {
        return service.validarQr(datos.codigo(), identidad(request));
    }

    @PostMapping("/no-asistio/{inscripcionId}")
    public CheckinEstadoResponse noAsistio(@PathVariable Long inscripcionId,
                                          HttpServletRequest request) {
        return service.marcarNoAsistio(inscripcionId, identidad(request));
    }

    @GetMapping("/vuelo/{vueloId}")
    public List<CheckinEstadoResponse> estadosVuelo(@PathVariable Long vueloId) {
        return service.estadosVuelo(vueloId);
    }

    private UUID identidad(HttpServletRequest request) {
        Object valor = request.getAttribute("capebe.usuarioId");
        if (valor instanceof UUID id) return id;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesion.");
    }
    private String correo(HttpServletRequest request) {
        Object valor = request.getAttribute("capebe.usuarioEmail");
        if (valor instanceof String email && !email.isBlank()) return email;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No se encontro tu cuenta.");
    }
}
