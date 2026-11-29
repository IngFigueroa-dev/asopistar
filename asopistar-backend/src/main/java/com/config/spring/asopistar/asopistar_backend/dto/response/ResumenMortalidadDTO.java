package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;
import java.math.BigDecimal;

/** Mortalidad acumulada de una siembra. */
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ResumenMortalidadDTO {
    private Integer    idSiembra;
    private String     estadoSiembra;
    private Integer    cantidadAlevinos;
    private Long       totalMuertes;
    /** totalMuertes / cantidadAlevinos * 100, con 2 decimales. */
    private BigDecimal tasaMortalidad;
    private String     causaPrincipal;       // código
    private String     nombreCausaPrincipal;
}
