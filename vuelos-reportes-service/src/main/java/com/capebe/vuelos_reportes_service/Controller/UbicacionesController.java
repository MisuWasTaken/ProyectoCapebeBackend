package com.capebe.vuelos_reportes_service.Controller;

import com.capebe.vuelos_reportes_service.Service.CatalogoChile;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/ubicaciones")
public class UbicacionesController {
    private final CatalogoChile catalogo;
    public UbicacionesController(CatalogoChile catalogo) { this.catalogo = catalogo; }

    @GetMapping
    public CatalogoChile.Catalogo regionesConComunas() { return catalogo.catalogo(); }

    @GetMapping("/regiones")
    public List<String> regiones() { return catalogo.regiones(); }

    @GetMapping("/regiones/{region}/comunas")
    public List<String> comunas(@PathVariable String region) { return catalogo.comunas(region); }
}
