package com.capebe.vuelos_reportes_service.Service;

import com.capebe.vuelos_reportes_service.Dto.EstadoVueloRequest;
import com.capebe.vuelos_reportes_service.Dto.ReporteVuelos;
import com.capebe.vuelos_reportes_service.Dto.VueloRequest;
import com.capebe.vuelos_reportes_service.Dto.VueloResponse;
import com.capebe.vuelos_reportes_service.Entity.EstadoVuelo;
import com.capebe.vuelos_reportes_service.Entity.Vuelo;
import com.capebe.vuelos_reportes_service.Exception.VueloInvalidoException;
import com.capebe.vuelos_reportes_service.Exception.VueloNoEncontradoException;
import com.capebe.vuelos_reportes_service.Repository.VuelosRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class VueloServiceImpl implements VueloService {

    private static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");
    private final VuelosRepository vuelosRepository;
    private final CatalogoChile catalogoChile;

    public VueloServiceImpl(VuelosRepository vuelosRepository, CatalogoChile catalogoChile) {
        this.vuelosRepository = vuelosRepository;
        this.catalogoChile = catalogoChile;
    }

    @Override
    public VueloResponse crear(VueloRequest request) {

        LocalDateTime fechaHora =
                LocalDateTime.of(request.fecha(), request.hora());

        if (!fechaHora.isAfter(LocalDateTime.now(ZONA_CHILE))) {
            throw new VueloInvalidoException(
                    "La fecha y hora del vuelo deben ser posteriores a la actual."
            );
        }

        if (request.cupos() == null || request.cupos() < 1) {
            throw new VueloInvalidoException("El minimo es de 1 pasajero.");
        }
        if (request.cupos() > 6) {
            throw new VueloInvalidoException("El maximo es de 6 pasajeros.");
        }
        if (!catalogoChile.esComuna(request.origen())) {
            throw new VueloInvalidoException("El origen debe ser una comuna valida de Chile.");
        }
        if (!catalogoChile.esComuna(request.destino())) {
            throw new VueloInvalidoException("El destino debe ser una comuna valida de Chile.");
        }

        Vuelo vuelo = new Vuelo();

        vuelo.setFecha(request.fecha());
        vuelo.setHora(request.hora());
        vuelo.setCupos(request.cupos());
        vuelo.setOrigen(catalogoChile.nombreComuna(request.origen()));
        vuelo.setDestino(catalogoChile.nombreComuna(request.destino()));
        vuelo.setEstado(EstadoVuelo.DISPONIBLE);

        Vuelo guardado = vuelosRepository.save(vuelo);

        return convertirRespuesta(guardado, LocalDateTime.now(ZONA_CHILE));
    }

    @Override
    public List<VueloResponse> obtenerTodos() {

        LocalDateTime ahora = LocalDateTime.now(ZONA_CHILE);
        return vuelosRepository.findAll()
                .stream()
                .map(vuelo -> convertirRespuesta(vuelo, ahora))
                .toList();
    }

    @Override
    public VueloResponse obtenerPorId(Long id) {
        return convertirRespuesta(buscarVuelo(id), LocalDateTime.now(ZONA_CHILE));
    }

    @Override
    public VueloResponse cambiarEstado(
            Long id,
            EstadoVueloRequest request
    ) {

        Vuelo vuelo = buscarVuelo(id);

        LocalDateTime ahora = LocalDateTime.now(ZONA_CHILE);
        if (request.estado() == EstadoVuelo.DISPONIBLE &&
                !LocalDateTime.of(vuelo.getFecha(), vuelo.getHora()).isAfter(ahora)) {
            throw new VueloInvalidoException("No se puede habilitar un vuelo pasado.");
        }

        vuelo.setEstado(request.estado());

        return convertirRespuesta(vuelosRepository.save(vuelo), ahora);
    }

    @Override
    public ReporteVuelos obtenerReporte() {

        List<VueloResponse> vuelos = obtenerTodos();

        return new ReporteVuelos(
                vuelos.size(),
                vuelos.stream().filter(vuelo -> vuelo.estado() == EstadoVuelo.DISPONIBLE).count(),
                vuelos.stream().filter(vuelo -> vuelo.estado() == EstadoVuelo.CERRADO).count(),
                vuelos.stream().filter(vuelo -> vuelo.estado() == EstadoVuelo.FINALIZADO).count(),
                vuelos.stream().filter(vuelo -> vuelo.estado() == EstadoVuelo.CANCELADO).count()
        );
    }

    private Vuelo buscarVuelo(Long id) {

        return vuelosRepository.findById(id)
                .orElseThrow(() ->
                        new VueloNoEncontradoException(
                                "Vuelo no encontrado."
                        )
                );
    }

    private VueloResponse convertirRespuesta(Vuelo vuelo, LocalDateTime ahora) {

        EstadoVuelo estado = vuelo.getEstado().segunHorario(
                LocalDateTime.of(vuelo.getFecha(), vuelo.getHora()), ahora
        );

        return new VueloResponse(
                vuelo.getId(),
                vuelo.getFecha(),
                vuelo.getHora(),
                Math.min(vuelo.getCupos(), 6),
                estado,
                vuelo.getOrigen(),
                vuelo.getDestino(),
                vuelo.getCreatedAt(),
                vuelo.getUpdatedAt()
        );
    }
}