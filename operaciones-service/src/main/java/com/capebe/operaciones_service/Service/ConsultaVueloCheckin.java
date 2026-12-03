package com.capebe.operaciones_service.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

@Component
public class ConsultaVueloCheckin {
    private final RestClient client;
    public record VueloDatos(Long id, LocalDate fecha, LocalTime hora, String estado) {}

    public ConsultaVueloCheckin(@Value("${VUELOS_SERVICE_URL:https://capebe-vuelos-v8bi.onrender.com}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
    public VueloDatos obtener(Long id) {
        ServletRequestAttributes contexto =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        String token = contexto == null ? null : contexto.getRequest().getHeader("Authorization");
        if (token == null || !token.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesion.");
        }
        try {
            VueloDatos v = client.get().uri("/api/v1/vuelos/{id}", id)
                    .header("Authorization", token).retrieve().body(VueloDatos.class);
            if (v == null || v.id() == null || v.fecha() == null || v.hora() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Vuelo no valido.");
            }
            return v;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No fue posible consultar el servicio de vuelos.", e);
        }
    }
}
