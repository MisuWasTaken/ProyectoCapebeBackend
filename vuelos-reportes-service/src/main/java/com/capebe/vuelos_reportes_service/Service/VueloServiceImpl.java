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

        if (!fechaHora.isAfter(LocalDateTime.now(ZoneId.of("America/Santiago")))) {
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

        return convertirRespuesta(guardado);
    }

    @Override
    public List<VueloResponse> obtenerTodos() {

        return vuelosRepository.findAll()
                .stream()
                .map(this::convertirRespuesta)
                .toList();
    }

    @Override
    public VueloResponse obtenerPorId(Long id) {
        return convertirRespuesta(buscarVuelo(id));
    }

    @Override
    public VueloResponse cambiarEstado(
            Long id,
            EstadoVueloRequest request
    ) {

        Vuelo vuelo = buscarVuelo(id);

        vuelo.setEstado(request.estado());

        return convertirRespuesta(
                vuelosRepository.save(vuelo)
        );
    }

    @Override
    public ReporteVuelos obtenerReporte() {

        return new ReporteVuelos(
                vuelosRepository.count(),
                vuelosRepository.countByEstado(EstadoVuelo.DISPONIBLE),
                vuelosRepository.countByEstado(EstadoVuelo.CERRADO),
                vuelosRepository.countByEstado(EstadoVuelo.FINALIZADO),
                vuelosRepository.countByEstado(EstadoVuelo.CANCELADO)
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

    private VueloResponse convertirRespuesta(Vuelo vuelo) {

        return new VueloResponse(
                vuelo.getId(),
                vuelo.getFecha(),
                vuelo.getHora(),
                Math.min(vuelo.getCupos(), 6),
                vuelo.getEstado(),
                vuelo.getOrigen(),
                vuelo.getDestino(),
                vuelo.getCreatedAt(),
                vuelo.getUpdatedAt()
        );
    }
}