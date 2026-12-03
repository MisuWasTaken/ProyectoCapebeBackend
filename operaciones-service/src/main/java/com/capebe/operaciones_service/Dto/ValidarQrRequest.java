package com.capebe.operaciones_service.Dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ValidarQrRequest(@NotBlank @Size(max = 256) String codigo) {}
