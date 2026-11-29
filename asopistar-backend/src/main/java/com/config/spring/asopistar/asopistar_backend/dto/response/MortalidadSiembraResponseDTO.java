package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MortalidadSiembraResponseDTO {
    private Integer       idMortalidad;
    private Integer       idSiembra;
    private LocalDate     fecha;
    private Integer       cantidad;
    private String        causa;          // código, p. ej. BAJO_OXIGENO
    private String        nombreCausa;    // texto para mostrar
    private String        descripcion;
    private LocalDateTime fechaRegistro;
    private String        registradoPor;  // nombre del usuario
}
