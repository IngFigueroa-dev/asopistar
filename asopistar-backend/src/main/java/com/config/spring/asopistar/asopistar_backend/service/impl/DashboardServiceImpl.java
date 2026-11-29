package com.config.spring.asopistar.asopistar_backend.service.impl;

import com.config.spring.asopistar.asopistar_backend.dto.response.AlertaDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.DashboardComercialDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.DashboardFinanzasDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.DashboardPlantaDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.DashboardProduccionDTO;
import com.config.spring.asopistar.asopistar_backend.repository.EnvioRepository;
import com.config.spring.asopistar.asopistar_backend.repository.IngresoRepository;
import com.config.spring.asopistar.asopistar_backend.repository.LoteCuartoFrioRepository;
import com.config.spring.asopistar.asopistar_backend.repository.PagoProductorRepository;
import com.config.spring.asopistar.asopistar_backend.repository.ProductorRepository;
import com.config.spring.asopistar.asopistar_backend.repository.RecepcionRepository;
import com.config.spring.asopistar.asopistar_backend.repository.SiembraRepository;
import com.config.spring.asopistar.asopistar_backend.repository.SeguimientoSiembraRepository;
import com.config.spring.asopistar.asopistar_backend.repository.TurnoPescaRepository;
import com.config.spring.asopistar.asopistar_backend.repository.EstanqueRepository;
import com.config.spring.asopistar.asopistar_backend.repository.ClienteRepository;
import com.config.spring.asopistar.asopistar_backend.dto.response.DashboardInsumosDTO;
import com.config.spring.asopistar.asopistar_backend.repository.DetalleEnvioLoteRepository;
import com.config.spring.asopistar.asopistar_backend.repository.InsumoRepository;
import com.config.spring.asopistar.asopistar_backend.repository.VentaInsumoRepository;
import com.config.spring.asopistar.asopistar_backend.repository.PuntoVentaRepository;
import com.config.spring.asopistar.asopistar_backend.repository.MortalidadSiembraRepository;
import com.config.spring.asopistar.asopistar_backend.dto.response.CausaMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.entity.CausaMortalidad;
import com.config.spring.asopistar.asopistar_backend.entity.Siembra;
import com.config.spring.asopistar.asopistar_backend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final SiembraRepository           siembraRepo;
    private final SeguimientoSiembraRepository seguimientoRepo;
    private final TurnoPescaRepository         turnoRepo;
    private final ProductorRepository          productorRepo;
    private final EstanqueRepository           estanqueRepo;
    private final RecepcionRepository          recepcionRepo;
    private final LoteCuartoFrioRepository     loteRepo;
    private final EnvioRepository              envioRepo;
    private final ClienteRepository            clienteRepo;
    private final PuntoVentaRepository         puntoVentaRepo;
    private final PagoProductorRepository      pagoRepo;
    private final IngresoRepository            ingresoRepo;
    private final DetalleEnvioLoteRepository detalleEnvioLoteRepo;
    private final InsumoRepository             insumoRepo;
    private final VentaInsumoRepository        ventaInsumoRepo;
    private final MortalidadSiembraRepository  mortalidadRepo;

    /** Umbral de mortalidad acumulada (%) a partir del cual una siembra genera alerta. */
    private static final double UMBRAL_MORTALIDAD_ALTA = 10.0;

    // ── Helpers de fecha ──────────────────────────────────────────────────────

    private int mesActual() {
        return LocalDate.now().getMonthValue();
    }

    private int anioActual() {
        return LocalDate.now().getYear();
    }

    // ── Producción ────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public DashboardProduccionDTO obtenerProduccion() {

        BigDecimal pesoPromedio = seguimientoRepo.findPesoPromedioUltimoSeguimiento();
        Long muertesActivas = mortalidadRepo.sumCantidadPorEstadoSiembra("EN_CURSO");
        List<CausaMortalidadDTO> porCausa = mortalidadPorCausa();

        return DashboardProduccionDTO.builder()
                // Siembras
                .siembrasActivas(siembraRepo.countSiembrasActivas())
                .totalSiembras(siembraRepo.countTotalSiembras())
                .siembrasListasParaCosechar(siembraRepo.countSiembrasListasParaCosechar())
                .alevinosTotalesActivos(siembraRepo.sumAlevinosActivos())
                // Seguimientos
                .siembrasSinSeguimiento(siembraRepo.countSiembrasSinSeguimiento())
                .pesoPromedioUltimoSeguimiento(
                        pesoPromedio != null ? pesoPromedio : BigDecimal.ZERO)
                // Turnos
                .turnosPendientes(turnoRepo.countByEstadoIn(
                        List.of("PENDIENTE", "CONFIRMADO")))
                .turnosEmergencia(turnoRepo.countEmergenciasPendientes())
                .turnosRealizados(turnoRepo.countByEstado("REALIZADO"))
                // Productores y estanques
                .productoresActivos(productorRepo.countByActivoTrue())
                .estanquesActivos(estanqueRepo.countByEstadoEstanque("ACTIVO"))
                // Mortalidad
                .muertesMes(mortalidadRepo.sumCantidadDesde(LocalDate.now().withDayOfMonth(1)))
                .muertesSiembrasActivas(muertesActivas)
                .tasaMortalidadActivas(tasa(muertesActivas, siembraRepo.sumAlevinosActivos()))
                .tasaMortalidadCosechadas(tasa(
                        mortalidadRepo.sumCantidadPorEstadoSiembra("COSECHADO"),
                        siembraRepo.findByEstado("COSECHADO").stream()
                                .mapToLong(s -> s.getCantidadAlevinos() != null ? s.getCantidadAlevinos() : 0).sum()))
                .siembrasMortalidadAlta(contarSiembrasMortalidadAlta())
                .causaPrincipalMortalidad(porCausa.isEmpty() ? null : porCausa.get(0).getNombre())
                .mortalidadPorCausa(porCausa)
                .build();
    }

    // ── Helpers de mortalidad ─────────────────────────────────────────────────

    private static BigDecimal tasa(Long muertes, Long alevinos) {
        if (muertes == null || alevinos == null || alevinos <= 0) return BigDecimal.ZERO.setScale(2);
        return BigDecimal.valueOf(muertes * 100.0 / alevinos).setScale(2, RoundingMode.HALF_UP);
    }

    /** Siembras EN_CURSO cuya mortalidad acumulada supera el umbral. */
    private long contarSiembrasMortalidadAlta() {
        Map<Integer, Long> muertes = new HashMap<>();
        for (Object[] f : mortalidadRepo.sumCantidadAgrupadoPorSiembra())
            muertes.put((Integer) f[0], ((Number) f[1]).longValue());
        long n = 0;
        for (Siembra s : siembraRepo.findByEstado("EN_CURSO")) {
            Integer alev = s.getCantidadAlevinos();
            if (alev != null && alev > 0
                    && muertes.getOrDefault(s.getIdSiembra(), 0L) * 100.0 / alev > UMBRAL_MORTALIDAD_ALTA) n++;
        }
        return n;
    }

    /** Muertes por causa en los últimos 90 días, de mayor a menor. */
    private List<CausaMortalidadDTO> mortalidadPorCausa() {
        List<CausaMortalidadDTO> lista = new ArrayList<>();
        for (Object[] f : mortalidadRepo.sumPorCausaDesde(LocalDate.now().minusDays(90))) {
            String codigo = (String) f[0];
            lista.add(CausaMortalidadDTO.builder()
                    .codigo(codigo)
                    .nombre(CausaMortalidad.nombreDe(codigo))
                    .cantidad(((Number) f[1]).longValue())
                    .build());
        }
        return lista;
    }

    // ── Planta ────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public DashboardPlantaDTO obtenerPlanta() {
        int mes  = mesActual();
        int anio = anioActual();

        return DashboardPlantaDTO.builder()
                // Recepciones
                .recepcionesMes(recepcionRepo.countRecepcionesMes(mes, anio))
                .recepcionesTotal(recepcionRepo.countRecepcionesTotal())
                .kilosRecibidosMes(recepcionRepo.sumKilosRecibidosMes(mes, anio))
                .kilosRecibidosTotal(recepcionRepo.sumKilosRecibidosTotal())
                // Cuarto frío
                .lotesDisponibles(loteRepo.countByEstadoTrue())
                .lotesDespachados(loteRepo.countByEstadoFalse())
                .kilosEnFrio(loteRepo.sumKilosDisponibles())
                // Procesamiento
                .lotesPendientesDecision(loteRepo.countByEstadoDecision("PENDIENTE_DECISION"))
                .build();
    }

    // ── Comercial ─────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public DashboardComercialDTO obtenerComercial() {
        int mes  = mesActual();
        int anio = anioActual();

        return DashboardComercialDTO.builder()
                // Envíos
                .enviosPreparados(envioRepo.countByEstado("PREPARADO"))
                .enviosEnCamino(envioRepo.countByEstado("EN_CAMINO"))
                .enviosEntregadosMes(envioRepo.countEntregadosMes(mes, anio))
                .enviosTotal(envioRepo.countTotal())
                // Kilos despachados: se calculan desde lotes despachados del mes
                // Este campo se completará cuando exista DetalleEnvioRepository con la query correspondiente.
                // Por ahora se retorna 0 para no bloquear el despliegue.
                .kilosDespachadosMes(detalleEnvioLoteRepo.sumKilosDespachadosMes(mes, anio))
                // Clientes y puntos
                .clientesTotal(clienteRepo.count())
                .puntosVentaActivos(puntoVentaRepo.countByActivoTrue())
                .build();
    }

    // ── Finanzas ──────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public DashboardFinanzasDTO obtenerFinanzas() {
        int mes  = mesActual();
        int anio = anioActual();

        return DashboardFinanzasDTO.builder()
                // Pagos a productores
                .totalPagado(pagoRepo.sumTotalPagado())
                .totalPendiente(pagoRepo.sumTotalPendiente())
                .cantidadPagados(pagoRepo.countPagados())
                .cantidadPendientes(pagoRepo.countPendientes())
                .pagadosMes(pagoRepo.sumPagadosMes(mes, anio))
                // Ingresos de ASOPISTAR
                .ingresosMes(ingresoRepo.sumIngresosMes(mes, anio))
                .ingresosTotal(ingresoRepo.sumIngresosTotal())
                .carteraPendiente(ingresoRepo.sumCarteraPendiente())
                .ingresosConSaldo(ingresoRepo.countIngresosConSaldo())
                .ingresosPescadoMes(ingresoRepo.sumIngresosPescadoMes(mes, anio))
                .ingresosInsumosMes(ingresoRepo.sumIngresosInsumosMes(mes, anio))
                .build();
    }

    // ── Alertas ───────────────────────────────────────────────────────────────

    /**
     * Genera alertas operativas evaluando condiciones de negocio en tiempo real.
     * Solo se incluye una alerta si la condición se cumple — si todo está bien,
     * la lista retorna vacía (el frontend muestra "Sin alertas pendientes").
     *
     * Umbrales configurados:
     * - Siembras sin seguimiento: cualquier cantidad genera alerta ALTA
     * - Turnos de emergencia pendientes: cualquier cantidad genera alerta ALTA
     * - Pagos pendientes: cualquier cantidad genera alerta MEDIA
     * - Lotes pendientes de decisión: cualquier cantidad genera alerta MEDIA
     * - Envíos preparados sin despachar: > 0 genera alerta BAJA
     * - Cartera pendiente: > 0 genera alerta MEDIA
     */
    // ── Insumos ───────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public DashboardInsumosDTO obtenerInsumos() {
        int mes  = mesActual();
        int anio = anioActual();

        long totalInsumos   = insumoRepo.count();
        long insumosActivos = insumoRepo.findByEstado("ACTIVO").size();
        long bajoStock      = insumoRepo.findBajoStock().size();
        long ventasMes      = ventaInsumoRepo.findAll().stream()
            .filter(v -> v.getFecha() != null
                && v.getFecha().getMonthValue() == mes
                && v.getFecha().getYear() == anio)
            .count();
        java.math.BigDecimal valorVentasMes = ventaInsumoRepo.findAllWithDetalles().stream()
            .filter(v -> v.getFecha() != null
                && v.getFecha().getMonthValue() == mes
                && v.getFecha().getYear() == anio)
            .flatMap(v -> v.getDetalles().stream())
            .map(d -> d.getPrecioUnitario()
                .multiply(java.math.BigDecimal.valueOf(d.getCantidad())))
            .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        long ventasTotal = ventaInsumoRepo.count();

        return DashboardInsumosDTO.builder()
            .totalInsumos(totalInsumos)
            .insumosActivos(insumosActivos)
            .insumosBajoStock(bajoStock)
            .ventasMes(ventasMes)
            .valorVentasMes(valorVentasMes)
            .ventasTotal(ventasTotal)
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertaDTO> obtenerAlertas() {
        List<AlertaDTO> alertas = new ArrayList<>();

        // ── ALTA: biólogo sin visitar estanques activos ───────────────────────
        long sinSeguimiento = siembraRepo.countSiembrasSinSeguimiento();
        if (sinSeguimiento > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("ALTA")
                    .modulo("PRODUCCION")
                    .titulo("Siembras sin seguimiento")
                    .descripcion(sinSeguimiento + " siembra(s) activa(s) aún no han sido visitadas por el biólogo.")
                    .build());
        }

        // ── ALTA: siembras con mortalidad acumulada mayor al 10 % ─────────────
        long mortalidadAlta = contarSiembrasMortalidadAlta();
        if (mortalidadAlta > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("ALTA")
                    .modulo("PRODUCCION")
                    .titulo("Mortalidad alta")
                    .descripcion(mortalidadAlta + " siembra(s) en curso superan el 10 % de mortalidad. Revise la causa y pida visita del biólogo.")
                    .build());
        }

        // ── ALTA: turnos de emergencia pendientes ─────────────────────────────
        long emergencias = turnoRepo.countEmergenciasPendientes();
        if (emergencias > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("ALTA")
                    .modulo("PRODUCCION")
                    .titulo("Turnos de emergencia activos")
                    .descripcion(emergencias + " turno(s) de EMERGENCIA están pendientes o confirmados.")
                    .build());
        }

        // ── MEDIA: pagos a productores sin completar ──────────────────────────
        long pagosPendientes = pagoRepo.countPendientes();
        if (pagosPendientes > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("MEDIA")
                    .modulo("FINANZAS")
                    .titulo("Pagos pendientes a productores")
                    .descripcion(pagosPendientes + " pago(s) a productores aún no han sido completados.")
                    .build());
        }

        // ── MEDIA: lotes en cuarto frío sin decisión ──────────────────────────
        long lotesSinDecision = loteRepo.countByEstadoDecision("PENDIENTE_DECISION");
        if (lotesSinDecision > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("MEDIA")
                    .modulo("PLANTA")
                    .titulo("Lotes pendientes de decisión")
                    .descripcion(lotesSinDecision + " lote(s) en cuarto frío esperan asignación de destino.")
                    .build());
        }

        // ── BAJA: envíos preparados listos para despachar ─────────────────────
        long enviosPreparados = envioRepo.countByEstado("PREPARADO");
        if (enviosPreparados > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("BAJA")
                    .modulo("COMERCIAL")
                    .titulo("Envíos listos para despachar")
                    .descripcion(enviosPreparados + " envío(s) están preparados y esperan ser despachados.")
                    .build());
        }

        // ── MEDIA: cartera pendiente de cobro ─────────────────────────────────
        BigDecimal cartera = ingresoRepo.sumCarteraPendiente();
        if (cartera != null && cartera.compareTo(BigDecimal.ZERO) > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("MEDIA")
                    .modulo("FINANZAS")
                    .titulo("Cartera pendiente de cobro")
                    .descripcion("Hay $" + String.format("%,.0f", cartera) + " en ingresos sin cobrar completamente.")
                    .build());
        }

        // ── ALTA: insumos bajo stock mínimo ──────────────────────────────────────
        long bajoStock = insumoRepo.findBajoStock().size();
        if (bajoStock > 0) {
            alertas.add(AlertaDTO.builder()
                    .prioridad("ALTA")
                    .modulo("INSUMOS")
                    .titulo("Insumos bajo stock mínimo")
                    .descripcion(bajoStock + " insumo(s) han caído por debajo del stock mínimo configurado.")
                    .build());
        }

        return alertas;
    }
}
