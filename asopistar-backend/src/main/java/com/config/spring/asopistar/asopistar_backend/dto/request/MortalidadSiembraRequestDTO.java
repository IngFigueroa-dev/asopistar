package com.config.spring.asopistar.asopistar_backend.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MortalidadSiembraRequestDTO {

    @NotNull(message = "La siembra es obligatoria")
    private Integer idSiembra;

    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fecha;

    @NotNull(message = "La cantidad de peces muertos es obligatoria")
    @Min(value = 1, message = "La cantidad debe ser al menos 1")
    private Integer cantidad;

    @NotBlank(message = "La causa es obligatoria")
    private String causa;

    @Size(max = 255, message = "La descripción admite máximo 255 caracteres")
    private String descripcion;
}
