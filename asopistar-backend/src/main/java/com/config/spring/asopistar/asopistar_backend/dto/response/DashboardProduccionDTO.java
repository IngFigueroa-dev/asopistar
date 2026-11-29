package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * KPIs del módulo de producción para el Dashboard.
 * Consumido por: ADMINISTRADOR_GENERAL, GERENTE_PLANTA, BIOLOGO, SECRETARIA.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardProduccionDTO {

    // ── Siembras ──────────────────────────────────────────────────────────────

    /** Siembras con estado EN_CURSO actualmente. */
    private Long siembrasActivas;

    /** Total histórico de siembras registradas. */
    private Long totalSiembras;

    /** Siembras EN_CURSO con al menos un seguimiento apto_cosecha = 'Y'. */
    private Long siembrasListasParaCosechar;

    /** Total de alevinos sembrados en siembras activas. */
    private Long alevinosTotalesActivos;

    // ── Seguimientos ──────────────────────────────────────────────────────────

    /** Siembras activas que NO tienen ningún seguimiento registrado. */
    private Long siembrasSinSeguimiento;

    /** Peso promedio (kg) del último seguimiento registrado en el sistema. */
    private BigDecimal pesoPromedioUltimoSeguimiento;

    // ── Turnos de pesca ───────────────────────────────────────────────────────

    /** Turnos con estado PENDIENTE o CONFIRMADO. */
    private Long turnosPendientes;

    /** Turnos con tipo_prioridad = EMERGENCIA y estado PENDIENTE o CONFIRMADO. */
    private Long turnosEmergencia;

    /** Total histórico de turnos realizados. */
    private Long turnosRealizados;

    // ── Productores ───────────────────────────────────────────────────────────

    /** Productores con activo = true. */
    private Long productoresActivos;

    /** Estanques con estado_estanque = ACTIVO. */
    private Long estanquesActivos;

    // ── Mortalidad ────────────────────────────────────────────────────────────

    /** Peces muertos registrados en el mes actual. */
    private Long muertesMes;

    /** Peces muertos registrados en las siembras EN_CURSO. */
    private Long muertesSiembrasActivas;

    /** muertesSiembrasActivas / alevinos de siembras EN_CURSO * 100. */
    private BigDecimal tasaMortalidadActivas;

    /** Tasa de mortalidad de las siembras ya cosechadas (ciclos cerrados). */
    private BigDecimal tasaMortalidadCosechadas;

    /** Siembras EN_CURSO con mortalidad acumulada mayor al 10 %. */
    private Long siembrasMortalidadAlta;

    /** Nombre de la causa con más muertes en los últimos 90 días (null si no hay). */
    private String causaPrincipalMortalidad;

    /** Muertes por causa en los últimos 90 días, de mayor a menor. */
    private List<CausaMortalidadDTO> mortalidadPorCausa;
}
