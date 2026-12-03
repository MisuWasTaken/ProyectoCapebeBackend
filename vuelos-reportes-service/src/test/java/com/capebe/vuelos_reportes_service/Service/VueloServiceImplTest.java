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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class VueloServiceImplTest {

    @Mock
    private VuelosRepository vuelosRepository;

    @Mock
    private CatalogoChile catalogoChile;

    @InjectMocks
    private VueloServiceImpl vueloService;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6})
    public void crearVueloCorrectamente(int cupos) {

        VueloRequest request = new VueloRequest(
                LocalDate.now().plusDays(2),
                LocalTime.of(15, 30),
                cupos,
                "Santiago",
                "Talcahuano"
        );

        when(catalogoChile.esComuna("Santiago")).thenReturn(true);
        when(catalogoChile.esComuna("Talcahuano")).thenReturn(true);
        when(catalogoChile.nombreComuna("Santiago")).thenReturn("Santiago");
        when(catalogoChile.nombreComuna("Talcahuano")).thenReturn("Talcahuano");
        when(vuelosRepository.save(any(Vuelo.class))).thenAnswer(invocation -> {
            Vuelo vuelo = invocation.getArgument(0);
            vuelo.setId(1L);
            return vuelo;
        });

        VueloResponse respuesta = vueloService.crear(request);

        assertNotNull(respuesta);
        assertEquals(1L, respuesta.id());
        assertEquals(cupos, respuesta.cupos());
        assertEquals(EstadoVuelo.DISPONIBLE, respuesta.estado());

        verify(vuelosRepository, times(1)).save(argThat(vuelo -> vuelo.getCupos() == cupos));
    }

    @Test
    public void rechazarVueloConFechaPasada() {

        VueloRequest request = new VueloRequest(
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                6,
                "Santiago",
                "Talcahuano"
        );

        assertThrows(VueloInvalidoException.class, () -> vueloService.crear(request));

        verify(vuelosRepository, never()).save(any(Vuelo.class));
    }

    @Test
    public void rechazarSieteCupos() {
        var solicitud = new VueloRequest(LocalDate.now().plusDays(3), LocalTime.of(12, 0),
                7, "Santiago", "Talcahuano");
        var error = assertThrows(VueloInvalidoException.class, () -> vueloService.crear(solicitud));
        assertEquals("El maximo es de 6 pasajeros.", error.getMessage());
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void rechazarCeroCupos() {
        var solicitud = new VueloRequest(LocalDate.now().plusDays(3), LocalTime.of(12, 0),
                0, "Santiago", "Talcahuano");
        var error = assertThrows(VueloInvalidoException.class, () -> vueloService.crear(solicitud));
        assertEquals("El minimo es de 1 pasajero.", error.getMessage());
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void rechazarCuposNegativos() {
        var solicitud = new VueloRequest(LocalDate.now().plusDays(3), LocalTime.of(12, 0),
                -1, "Santiago", "Talcahuano");
        var error = assertThrows(VueloInvalidoException.class, () -> vueloService.crear(solicitud));
        assertEquals("El minimo es de 1 pasajero.", error.getMessage());
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void rechazarComunaInexistente() {
        var solicitud = new VueloRequest(LocalDate.now().plusDays(3), LocalTime.of(12, 0),
                6, "Ciudad inventada", "Talcahuano");
        assertThrows(VueloInvalidoException.class, () -> vueloService.crear(solicitud));
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void obtenerTodosLosVuelos() {

        Vuelo vuelo1 = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);
        Vuelo vuelo2 = crearVueloPrueba(2L, EstadoVuelo.CERRADO);

        when(vuelosRepository.findAll()).thenReturn(List.of(vuelo1, vuelo2));

        List<VueloResponse> vuelos = vueloService.obtenerTodos();

        assertEquals(2, vuelos.size());
        verify(vuelosRepository, times(1)).findAll();
    }

    @Test
    public void obtenerVueloPorId() {

        Vuelo vuelo = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);

        when(vuelosRepository.findById(1L)).thenReturn(Optional.of(vuelo));

        VueloResponse respuesta = vueloService.obtenerPorId(1L);

        assertEquals(1L, respuesta.id());
        assertEquals(EstadoVuelo.DISPONIBLE, respuesta.estado());
    }

    @Test
    public void errorCuandoVueloNoExiste() {

        when(vuelosRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
                VueloNoEncontradoException.class,
                () -> vueloService.obtenerPorId(99L)
        );
    }

    @Test
    public void cambiarEstadoCorrectamente() {

        Vuelo vuelo = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);

        when(vuelosRepository.findById(1L)).thenReturn(Optional.of(vuelo));
        when(vuelosRepository.save(any(Vuelo.class))).thenReturn(vuelo);

        EstadoVueloRequest request = new EstadoVueloRequest(EstadoVuelo.CERRADO);

        VueloResponse respuesta = vueloService.cambiarEstado(1L, request);

        assertEquals(EstadoVuelo.CERRADO, respuesta.estado());
        verify(vuelosRepository, times(1)).save(vuelo);
    }

    @Test
    public void generarReporteCorrectamente() {

        Vuelo disponible = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);
        Vuelo cerrado = crearVueloPrueba(2L, EstadoVuelo.DISPONIBLE);
        Vuelo finalizado = crearVueloPrueba(3L, EstadoVuelo.DISPONIBLE);
        Vuelo cancelado = crearVueloPrueba(4L, EstadoVuelo.CANCELADO);
        fijarFechaHora(cerrado, LocalDateTime.now(ZoneId.of("America/Santiago")).minusMinutes(30));
        fijarFechaHora(finalizado, LocalDateTime.now(ZoneId.of("America/Santiago")).minusMonths(2));
        fijarFechaHora(cancelado, LocalDateTime.now(ZoneId.of("America/Santiago")).minusDays(2));
        when(vuelosRepository.findAll()).thenReturn(List.of(disponible, cerrado, finalizado, cancelado));

        ReporteVuelos reporte = vueloService.obtenerReporte();

        assertEquals(4, reporte.totalVuelos());
        assertEquals(1, reporte.vuelosDisponibles());
        assertEquals(1, reporte.vuelosCerrados());
        assertEquals(1, reporte.vuelosFinalizados());
        assertEquals(1, reporte.vuelosCancelados());
    }

    @Test
    public void obtenerVueloAntiguoComoFinalizado() {
        Vuelo vuelo = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);
        fijarFechaHora(vuelo, LocalDateTime.now(ZoneId.of("America/Santiago")).minusMonths(2));
        when(vuelosRepository.findById(1L)).thenReturn(Optional.of(vuelo));

        assertEquals(EstadoVuelo.FINALIZADO, vueloService.obtenerPorId(1L).estado());
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void obtenerVueloIniciadoComoCerrado() {
        Vuelo vuelo = crearVueloPrueba(1L, EstadoVuelo.DISPONIBLE);
        fijarFechaHora(vuelo, LocalDateTime.now(ZoneId.of("America/Santiago")).minusMinutes(30));
        when(vuelosRepository.findById(1L)).thenReturn(Optional.of(vuelo));

        assertEquals(EstadoVuelo.CERRADO, vueloService.obtenerPorId(1L).estado());
    }

    @Test
    public void noHabilitarVueloPasado() {
        Vuelo vuelo = crearVueloPrueba(1L, EstadoVuelo.CERRADO);
        fijarFechaHora(vuelo, LocalDateTime.now(ZoneId.of("America/Santiago")).minusDays(2));
        when(vuelosRepository.findById(1L)).thenReturn(Optional.of(vuelo));

        assertThrows(VueloInvalidoException.class, () -> vueloService.cambiarEstado(1L,
                new EstadoVueloRequest(EstadoVuelo.DISPONIBLE)));
        verify(vuelosRepository, never()).save(any());
    }

    @Test
    public void respetarLimitesDeHorario() {
        LocalDateTime inicio = LocalDateTime.of(2026, 12, 3, 12, 0);
        assertEquals(EstadoVuelo.DISPONIBLE, EstadoVuelo.DISPONIBLE.segunHorario(inicio, inicio.minusSeconds(1)));
        assertEquals(EstadoVuelo.CERRADO, EstadoVuelo.DISPONIBLE.segunHorario(inicio, inicio));
        assertEquals(EstadoVuelo.CERRADO, EstadoVuelo.CERRADO.segunHorario(inicio, inicio.plusMinutes(59)));
        assertEquals(EstadoVuelo.FINALIZADO, EstadoVuelo.CERRADO.segunHorario(inicio, inicio.plusHours(1)));
        assertEquals(EstadoVuelo.CANCELADO, EstadoVuelo.CANCELADO.segunHorario(inicio, inicio.plusDays(1)));
        assertEquals(EstadoVuelo.FINALIZADO, EstadoVuelo.FINALIZADO.segunHorario(inicio, inicio.minusDays(1)));
        assertEquals(EstadoVuelo.CERRADO, EstadoVuelo.CERRADO.segunHorario(inicio, inicio.minusDays(1)));
    }

    private void fijarFechaHora(Vuelo vuelo, LocalDateTime fechaHora) {
        vuelo.setFecha(fechaHora.toLocalDate());
        vuelo.setHora(fechaHora.toLocalTime());
    }

    private Vuelo crearVueloPrueba(Long id, EstadoVuelo estado) {

        Vuelo vuelo = new Vuelo();

        vuelo.setId(id);
        vuelo.setFecha(LocalDate.now().plusDays(2));
        vuelo.setHora(LocalTime.of(15, 30));
        vuelo.setCupos(6);
        vuelo.setEstado(estado);
        vuelo.setOrigen("Santiago");
        vuelo.setDestino("Talcahuano");
        vuelo.setCreatedAt(LocalDateTime.now());
        vuelo.setUpdatedAt(LocalDateTime.now());

        return vuelo;
    }
}