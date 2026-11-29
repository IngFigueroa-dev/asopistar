package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;

/** Una causa del catálogo, o el total de muertes de esa causa en el dashboard. */
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class CausaMortalidadDTO {
    private String codigo;
    private String nombre;
    private String recomendacion;
    private Long   cantidad;   // solo en el dashboard
}
