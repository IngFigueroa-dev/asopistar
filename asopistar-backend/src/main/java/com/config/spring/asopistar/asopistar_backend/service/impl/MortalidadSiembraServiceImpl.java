package com.config.spring.asopistar.asopistar_backend.service.impl;

import com.config.spring.asopistar.asopistar_backend.dto.request.MortalidadSiembraRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.CausaMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MortalidadSiembraResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.ResumenMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.RiesgoMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.entity.CausaMortalidad;
import com.config.spring.asopistar.asopistar_backend.entity.MortalidadSiembra;
import com.config.spring.asopistar.asopistar_backend.entity.SeguimientoSiembra;
import com.config.spring.asopistar.asopistar_backend.entity.Siembra;
import com.config.spring.asopistar.asopistar_backend.entity.Usuario;
import com.config.spring.asopistar.asopistar_backend.exception.BusinessException;
import com.config.spring.asopistar.asopistar_backend.exception.ResourceNotFoundException;
import com.config.spring.asopistar.asopistar_backend.integration.GeminiClient;
import com.config.spring.asopistar.asopistar_backend.repository.MortalidadSiembraRepository;
import com.config.spring.asopistar.asopistar_backend.repository.SeguimientoSiembraRepository;
import com.config.spring.asopistar.asopistar_backend.repository.SiembraRepository;
import com.config.spring.asopistar.asopistar_backend.service.MortalidadSiembraService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MortalidadSiembraServiceImpl implements MortalidadSiembraService {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final MortalidadSiembraRepository mortalidadRepo;
    private final SiembraRepository siembraRepo;
    private final SeguimientoSiembraRepository seguimientoRepo;
    private final GeminiClient geminiClient;

    // ── Catálogo ──────────────────────────────────────────────────────────────

    @Override
    public List<CausaMortalidadDTO> listarCausas() {
        return Arrays.stream(CausaMortalidad.values())
            .map(c -> CausaMortalidadDTO.builder()
                .codigo(c.name()).nombre(c.getNombre())
                .recomendacion(c.getRecomendacion()).build())
            .collect(Collectors.toList());
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<MortalidadSiembraResponseDTO> listarPorSiembra(Integer idSiembra) {
        return mortalidadRepo.findBySiembraIdSiembraOrderByFechaDescIdMortalidadDesc(idSiembra)
            .stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public MortalidadSiembraResponseDTO buscarPorId(Integer id) {
        return toDTO(buscar(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumenMortalidadDTO> resumen(Integer idProductor) {
        Map<Integer, Long> muertesPorSiembra = new HashMap<>();
        for (Object[] fila : mortalidadRepo.sumCantidadAgrupadoPorSiembra()) {
            muertesPorSiembra.put((Integer) fila[0], ((Number) fila[1]).longValue());
        }
        // causa principal por siembra
        Map<Integer, Map<String, Long>> causas = new HashMap<>();
        for (MortalidadSiembra m : mortalidadRepo.findAll()) {
            causas.computeIfAbsent(m.getSiembra().getIdSiembra(), k -> new HashMap<>())
                .merge(m.getCausa(), m.getCantidad().longValue(), Long::sum);
        }
        return siembraRepo.findAll().stream()
            .filter(s -> idProductor == null || (s.getEstanque() != null
                && s.getEstanque().getProductor() != null
                && idProductor.equals(s.getEstanque().getProductor().getIdProductor())))
            .map(s -> {
                long total = muertesPorSiembra.getOrDefault(s.getIdSiembra(), 0L);
                String principal = causas.getOrDefault(s.getIdSiembra(), Map.of()).entrySet().stream()
                    .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
                return ResumenMortalidadDTO.builder()
                    .idSiembra(s.getIdSiembra())
                    .estadoSiembra(s.getEstado())
                    .cantidadAlevinos(s.getCantidadAlevinos())
                    .totalMuertes(total)
                    .tasaMortalidad(tasa(total, s.getCantidadAlevinos()))
                    .causaPrincipal(principal)
                    .nombreCausaPrincipal(principal != null ? CausaMortalidad.nombreDe(principal) : null)
                    .build();
            })
            .collect(Collectors.toList());
    }

    // ── Registro ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public MortalidadSiembraResponseDTO crear(MortalidadSiembraRequestDTO dto) {
        Siembra siembra = siembraRepo.findById(dto.getIdSiembra())
            .orElseThrow(() -> new ResourceNotFoundException("Siembra no encontrada"));
        if (!"EN_CURSO".equals(siembra.getEstado()))
            throw new BusinessException("Solo se puede registrar mortalidad en siembras EN_CURSO.");

        CausaMortalidad causa = CausaMortalidad.deCodigo(dto.getCausa());
        if (causa == null)
            throw new BusinessException("La causa \"" + dto.getCausa() + "\" no está en el catálogo.");
        String descripcion = dto.getDescripcion() != null ? dto.getDescripcion().trim() : null;
        if (causa == CausaMortalidad.OTRA && (descripcion == null || descripcion.isEmpty()))
            throw new BusinessException("Si la causa es \"Otra\", describa qué pasó.");

        LocalDate hoy = LocalDate.now(BOGOTA);
        if (dto.getFecha().isAfter(hoy))
            throw new BusinessException("La fecha no puede ser posterior a hoy.");
        if (siembra.getFechaSiembra() != null && dto.getFecha().isBefore(siembra.getFechaSiembra()))
            throw new BusinessException("La fecha no puede ser anterior a la siembra ("
                + siembra.getFechaSiembra() + ").");

        long yaMuertos = mortalidadRepo.sumCantidadPorSiembra(siembra.getIdSiembra());
        long vivos = siembra.getCantidadAlevinos() - yaMuertos;
        if (dto.getCantidad() > vivos)
            throw new BusinessException("La cantidad (" + dto.getCantidad()
                + ") supera los peces que quedan en la siembra (" + Math.max(vivos, 0)
                + " de " + siembra.getCantidadAlevinos() + " sembrados).");

        MortalidadSiembra m = MortalidadSiembra.builder()
            .siembra(siembra)
            .fecha(dto.getFecha())
            .cantidad(dto.getCantidad())
            .causa(causa.name())
            .descripcion(descripcion == null || descripcion.isEmpty() ? null : descripcion)
            .fechaRegistro(LocalDateTime.now(BOGOTA))
            .registradoPor(usuarioActual())
            .build();
        return toDTO(mortalidadRepo.save(m));
    }

    @Override
    @Transactional
    public void eliminar(Integer id) {
        MortalidadSiembra m = buscar(id);
        if (!"EN_CURSO".equals(m.getSiembra().getEstado()))
            throw new BusinessException("Solo se pueden corregir registros de siembras EN_CURSO.");
        mortalidadRepo.delete(m);
    }

    // ── Riesgo por reglas ─────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public RiesgoMortalidadDTO evaluarRiesgo(Integer idSiembra) {
        Siembra s = siembraRepo.findById(idSiembra)
            .orElseThrow(() -> new ResourceNotFoundException("Siembra no encontrada"));
        List<MortalidadSiembra> registros =
            mortalidadRepo.findBySiembraIdSiembraOrderByFechaDescIdMortalidadDesc(idSiembra);
        List<SeguimientoSiembra> segs = seguimientoRepo.findBySiembraIdSiembraOrderByFechaVisitaDesc(idSiembra);

        LocalDate hoy = LocalDate.now(BOGOTA);
        int alevinos = s.getCantidadAlevinos() != null ? s.getCantidadAlevinos() : 0;
        long total = registros.stream().mapToLong(MortalidadSiembra::getCantidad).sum();
        long ult7 = registros.stream().filter(m -> !m.getFecha().isBefore(hoy.minusDays(7)))
            .mapToLong(MortalidadSiembra::getCantidad).sum();
        BigDecimal tasaTotal = tasa(total, alevinos);
        BigDecimal tasa7 = tasa(ult7, alevinos);

        int puntos = 0;
        List<String> motivos = new ArrayList<>();
        Set<String> recomendaciones = new LinkedHashSet<>();

        // 1. Mortalidad acumulada
        if (tasaTotal.compareTo(BigDecimal.valueOf(10)) >= 0) {
            puntos += 3; motivos.add("La mortalidad acumulada es de " + tasaTotal + " %, por encima del 10 %.");
        } else if (tasaTotal.compareTo(BigDecimal.valueOf(5)) >= 0) {
            puntos += 2; motivos.add("La mortalidad acumulada es de " + tasaTotal + " %, entre el 5 y el 10 %.");
        } else if (tasaTotal.compareTo(BigDecimal.valueOf(2)) >= 0) {
            puntos += 1; motivos.add("La mortalidad acumulada es de " + tasaTotal + " %.");
        }

        // 2. Muertes recientes
        if (tasa7.compareTo(BigDecimal.valueOf(2)) >= 0) {
            puntos += 3; motivos.add("En los últimos 7 días murieron " + ult7 + " peces (" + tasa7 + " % de la siembra).");
        } else if (tasa7.compareTo(new BigDecimal("0.5")) >= 0) {
            puntos += 1; motivos.add("En los últimos 7 días murieron " + ult7 + " peces.");
        }

        // 3. La misma causa se repite en el último mes
        Map<String, Long> vecesPorCausa = registros.stream()
            .filter(m -> !m.getFecha().isBefore(hoy.minusDays(30)))
            .collect(Collectors.groupingBy(MortalidadSiembra::getCausa, Collectors.counting()));
        vecesPorCausa.forEach((causa, veces) -> {
            CausaMortalidad c = CausaMortalidad.deCodigo(causa);
            if (c != null) recomendaciones.add(c.getRecomendacion());
        });
        Optional<Map.Entry<String, Long>> repetida = vecesPorCausa.entrySet().stream()
            .filter(e -> e.getValue() >= 3).max(Map.Entry.comparingByValue());
        if (repetida.isPresent()) {
            puntos += 1;
            motivos.add("\"" + CausaMortalidad.nombreDe(repetida.get().getKey()) + "\" se repitió "
                + repetida.get().getValue() + " veces en el último mes.");
        }

        // 4. Último seguimiento del biólogo
        if (segs.isEmpty()) {
            puntos += 1; motivos.add("La siembra aún no tiene seguimientos del biólogo.");
            recomendaciones.add("Solicite una visita del biólogo para revisar el estanque.");
        } else {
            SeguimientoSiembra u = segs.get(0);
            if ("MALA".equals(u.getCondicionAgua())) {
                puntos += 2; motivos.add("En la última visita el agua estaba en condición MALA.");
                recomendaciones.add(CausaMortalidad.CALIDAD_AGUA.getRecomendacion());
            } else if ("REGULAR".equals(u.getCondicionAgua())) {
                puntos += 1; motivos.add("En la última visita el agua estaba en condición REGULAR.");
            }
            if ("CRITICO".equals(u.getEstadoSalud())) {
                puntos += 2; motivos.add("En la última visita el estado de salud fue CRÍTICO.");
                recomendaciones.add(CausaMortalidad.ENFERMEDAD.getRecomendacion());
            } else if ("CON_SIGNOS_ENFERMEDAD".equals(u.getEstadoSalud())) {
                puntos += 1; motivos.add("En la última visita se vieron signos de enfermedad.");
                recomendaciones.add(CausaMortalidad.ENFERMEDAD.getRecomendacion());
            }
            long dias = ChronoUnit.DAYS.between(u.getFechaVisita(), hoy);
            if ("EN_CURSO".equals(s.getEstado()) && dias > 30) {
                puntos += 1; motivos.add("La última visita del biólogo fue hace " + dias + " días.");
                recomendaciones.add("Programe una nueva visita del biólogo.");
            }
            // 5. Peces que faltan según el conteo del biólogo y no están registrados
            if (u.getCantidadEstimada() != null && alevinos > 0) {
                long faltantes = (alevinos - total) - u.getCantidadEstimada();
                if (faltantes > alevinos * 0.05) {
                    puntos += 1;
                    motivos.add("El biólogo estimó " + u.getCantidadEstimada() + " peces vivos: faltan unos "
                        + faltantes + " que no aparecen como muertes registradas.");
                    recomendaciones.add("Registre todas las muertes que observe, aunque sean pocas, para que el análisis sea confiable.");
                }
            }
        }

        String nivel = puntos >= 5 ? "ALTO" : puntos >= 2 ? "MEDIO" : "BAJO";
        if (motivos.isEmpty()) motivos.add("No hay señales de riesgo con los datos registrados.");
        if (recomendaciones.isEmpty())
            recomendaciones.add("Siga registrando las muertes y mantenga los seguimientos del biólogo al día.");

        return RiesgoMortalidadDTO.builder()
            .idSiembra(idSiembra).nivel(nivel).puntaje(puntos)
            .tasaMortalidad(tasaTotal).totalMuertes(total).muertesUltimos7Dias(ult7)
            .motivos(motivos).recomendaciones(new ArrayList<>(recomendaciones))
            .build();
    }

    // ── Análisis con Gemini ───────────────────────────────────────────────────

    private static final String GUIA_IA = """
        Eres un asesor técnico en piscicultura de agua dulce para pequeños productores de la
        asociación ASOPISTAR (Colombia), que cultivan principalmente tilapia, cachama y trucha.
        Recibirás los datos reales de una siembra: especie, fechas, alevinos sembrados, los
        registros de peces muertos con su causa, los seguimientos del biólogo y un riesgo
        calculado por reglas.

        Responde en español sencillo, para un productor sin formación técnica, con este formato
        exacto y sin tablas:
        **Qué está pasando:** 2 o 3 frases que expliquen la causa más probable con base en los datos.
        **Riesgo para las próximas semanas:** BAJO, MEDIO o ALTO y por qué, en 1 o 2 frases.
        **Qué hacer ahora:** de 3 a 5 viñetas con acciones concretas y fáciles de aplicar.
        **Para que no vuelva a pasar:** de 2 a 3 viñetas de prevención.

        Reglas: usa solo los datos recibidos y no inventes cifras. Si los datos no alcanzan para
        concluir, dilo y recomienda la visita del biólogo. No recetes medicamentos ni dosis; para
        tratamientos remite al biólogo. Referencias generales: en tilapia y cachama una mortalidad
        acumulada menor al 5 % por ciclo es buena y mayor al 10 % es preocupante; muchas muertes al
        amanecer suelen indicar falta de oxígeno; las muertes tras pesca o transporte, estrés por
        manejo; el agua turbia o con mal olor, exceso de alimento o materia orgánica.
        Máximo 220 palabras.
        """;

    @Override
    @Transactional(readOnly = true)
    public RiesgoMortalidadDTO analizarConIa(Integer idSiembra) {
        RiesgoMortalidadDTO riesgo = evaluarRiesgo(idSiembra);
        Siembra s = siembraRepo.findById(idSiembra).orElseThrow();
        List<MortalidadSiembra> registros =
            mortalidadRepo.findBySiembraIdSiembraOrderByFechaDescIdMortalidadDesc(idSiembra);
        List<SeguimientoSiembra> segs = seguimientoRepo.findBySiembraIdSiembraOrderByFechaVisitaDesc(idSiembra);
        LocalDate hoy = LocalDate.now(BOGOTA);

        StringBuilder d = new StringBuilder();
        d.append("Fecha de hoy: ").append(hoy).append('\n');
        d.append("Especie: ").append(s.getEspecie() != null ? s.getEspecie().getNombre() : "sin dato").append('\n');
        d.append("Estado de la siembra: ").append(s.getEstado()).append('\n');
        d.append("Fecha de siembra: ").append(s.getFechaSiembra())
            .append(" (hace ").append(ChronoUnit.DAYS.between(s.getFechaSiembra(), hoy)).append(" días)\n");
        d.append("Alevinos sembrados: ").append(s.getCantidadAlevinos())
            .append(", peso inicial promedio: ").append(s.getPromedioInicial()).append(" g\n");
        d.append("Muertes registradas: ").append(riesgo.getTotalMuertes())
            .append(" (tasa acumulada ").append(riesgo.getTasaMortalidad()).append(" %), ")
            .append(riesgo.getMuertesUltimos7Dias()).append(" en los últimos 7 días\n\n");

        d.append("Registros de mortalidad (más recientes primero):\n");
        if (registros.isEmpty()) d.append("- ninguno\n");
        registros.stream().limit(30).forEach(m -> d.append("- ").append(m.getFecha()).append(": ")
            .append(m.getCantidad()).append(" peces, causa: ").append(CausaMortalidad.nombreDe(m.getCausa()))
            .append(m.getDescripcion() != null ? " (" + m.getDescripcion() + ")" : "").append('\n'));

        d.append("\nSeguimientos del biólogo (más recientes primero):\n");
        if (segs.isEmpty()) d.append("- ninguno\n");
        segs.stream().limit(8).forEach(g -> d.append("- ").append(g.getFechaVisita())
            .append(": peso promedio ").append(g.getPesoPromedio()).append(" g, peces estimados ")
            .append(g.getCantidadEstimada()).append(", agua ").append(g.getCondicionAgua())
            .append(", salud ").append(g.getEstadoSalud())
            .append(g.getObservaciones() != null ? ", obs: " + g.getObservaciones() : "").append('\n'));

        d.append("\nRiesgo calculado por reglas: ").append(riesgo.getNivel())
            .append(". Motivos: ").append(String.join(" ", riesgo.getMotivos())).append('\n');
        d.append("\nAnaliza esta siembra.");

        List<Map<String, Object>> contents = List.of(
            Map.of("role", "user", "parts", List.of(Map.of("text", d.toString()))));
        riesgo.setAnalisisIa(geminiClient.generarRespuesta(GUIA_IA, contents, 1500));
        return riesgo;
    }

    // ── Utilidades ────────────────────────────────────────────────────────────

    private MortalidadSiembra buscar(Integer id) {
        return mortalidadRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Registro de mortalidad no encontrado: " + id));
    }

    static BigDecimal tasa(long muertes, Integer alevinos) {
        if (alevinos == null || alevinos <= 0) return BigDecimal.ZERO.setScale(2);
        return BigDecimal.valueOf(muertes * 100.0 / alevinos).setScale(2, RoundingMode.HALF_UP);
    }

    private Usuario usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Usuario u ? u : null;
    }

    private MortalidadSiembraResponseDTO toDTO(MortalidadSiembra m) {
        Usuario u = m.getRegistradoPor();
        return MortalidadSiembraResponseDTO.builder()
            .idMortalidad(m.getIdMortalidad())
            .idSiembra(m.getSiembra().getIdSiembra())
            .fecha(m.getFecha())
            .cantidad(m.getCantidad())
            .causa(m.getCausa())
            .nombreCausa(CausaMortalidad.nombreDe(m.getCausa()))
            .descripcion(m.getDescripcion())
            .fechaRegistro(m.getFechaRegistro())
            .registradoPor(u != null ? (u.getNombre1() + " " + u.getApellido1()).trim() : null)
            .build();
    }
}
