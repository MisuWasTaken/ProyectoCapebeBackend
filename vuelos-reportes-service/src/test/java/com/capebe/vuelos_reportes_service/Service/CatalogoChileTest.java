package com.capebe.vuelos_reportes_service.Service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

public class CatalogoChileTest {
    @Test
    void catalogoCompleto() {
        var catalogo = new CatalogoChile(JsonMapper.builder().build());
        assertEquals(16, catalogo.regiones().size());
        assertEquals(346, catalogo.catalogo().regiones().stream()
                .mapToInt(region -> region.comunas().size()).sum());
        assertTrue(catalogo.comunas("Región Metropolitana de Santiago").contains("Padre Hurtado"));
        assertTrue(catalogo.esComuna("maipu"));
        assertEquals("Maipú", catalogo.nombreComuna("maipu"));
        assertFalse(catalogo.esComuna("Ciudad inventada"));
    }
}
