package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado del análisis de riesgo de mortalidad de una siembra.
 * El nivel y los motivos salen de reglas fijas (gratis, siempre disponibles);
 * analisisIa solo se llena cuando se pide el análisis con Gemini.
 */
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class RiesgoMortalidadDTO {
    private Integer      idSiembra;
    private String       nivel;              // BAJO, MEDIO, ALTO
    private Integer      puntaje;
    private BigDecimal   tasaMortalidad;     // acumulada, %
    private Long         totalMuertes;
    private Long         muertesUltimos7Dias;
    private List<String> motivos;
    private List<String> recomendaciones;
    private String       analisisIa;         // texto de Gemini (null si no se pidió)
}
