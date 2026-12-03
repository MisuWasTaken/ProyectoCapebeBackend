package com.capebe.vuelos_reportes_service.Service;

import tools.jackson.databind.json.JsonMapper;
import com.capebe.vuelos_reportes_service.Exception.VueloInvalidoException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Catalogo incluido con la aplicacion; no necesita una API externa en tiempo de ejecucion. */
@Component
public class CatalogoChile {
    public record Region(String region, List<String> comunas) {}
    public record Catalogo(List<Region> regiones) {}

    private final Catalogo datos;
    private final Map<String, String> comunasPorNombre;

    public CatalogoChile(JsonMapper objectMapper) {
        try (var stream = new ClassPathResource("data/chile-regiones-comunas.json").getInputStream()) {
            datos = objectMapper.readValue(stream, Catalogo.class);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar el catalogo de comunas.", e);
        }
        if (datos.regiones() == null || datos.regiones().size() != 16 ||
                datos.regiones().stream().mapToInt(r -> r.comunas().size()).sum() != 346) {
            throw new IllegalStateException("El catalogo de Chile debe contener 16 regiones y 346 comunas.");
        }
        comunasPorNombre = new LinkedHashMap<>();
        datos.regiones().forEach(r -> r.comunas().forEach(c -> comunasPorNombre.put(normalizar(c), c)));
    }

    public Catalogo catalogo() { return datos; }
    public List<String> regiones() { return datos.regiones().stream().map(Region::region).toList(); }
    public List<String> comunas(String region) {
        return datos.regiones().stream()
                .filter(r -> normalizar(r.region()).equals(normalizar(region)))
                .findFirst().map(Region::comunas)
                .orElseThrow(() -> new VueloInvalidoException("Region de Chile no encontrada."));
    }
    public boolean esComuna(String comuna) {
        return comuna != null && comunasPorNombre.containsKey(normalizar(comuna));
    }
    public String nombreComuna(String comuna) {
        String nombre = comuna == null ? null : comunasPorNombre.get(normalizar(comuna));
        if (nombre == null) throw new VueloInvalidoException("Comuna de Chile no encontrada.");
        return nombre;
    }
    private static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
