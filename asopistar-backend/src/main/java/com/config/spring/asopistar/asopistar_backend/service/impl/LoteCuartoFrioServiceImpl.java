package com.config.spring.asopistar.asopistar_backend.service.impl;

import com.config.spring.asopistar.asopistar_backend.dto.request.LoteDecisionRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.LoteCuartoFrioResponseDTO;
import com.config.spring.asopistar.asopistar_backend.entity.*;
import com.config.spring.asopistar.asopistar_backend.exception.BusinessException;
import com.config.spring.asopistar.asopistar_backend.exception.ResourceNotFoundException;
import com.config.spring.asopistar.asopistar_backend.repository.*;
import com.config.spring.asopistar.asopistar_backend.dto.request.EnvioRequestDTO;
import com.config.spring.asopistar.asopistar_backend.service.EnvioService;
import com.config.spring.asopistar.asopistar_backend.service.LoteCuartoFrioService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class LoteCuartoFrioServiceImpl implements LoteCuartoFrioService {

    private final LoteCuartoFrioRepository loteCuartoFrioRepository;
    private final EnvioService             envioService;

    public LoteCuartoFrioServiceImpl(
            LoteCuartoFrioRepository loteCuartoFrioRepository,
            EnvioService envioService) {
        this.loteCuartoFrioRepository = loteCuartoFrioRepository;
        this.envioService             = envioService;
    }

    @Override
    public List<LoteCuartoFrioResponseDTO> listarTodos() {
        return loteCuartoFrioRepository.findAll().stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<LoteCuartoFrioResponseDTO> listarDisponibles() {
        return loteCuartoFrioRepository.findByEstadoTrue().stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public LoteCuartoFrioResponseDTO buscarPorId(Integer id) {
        return mapToDTO(loteCuartoFrioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lote no encontrado con id: " + id)));
    }

    @Override
    @Transactional
    public LoteCuartoFrioResponseDTO procesarDecision(Integer idLote,
                                                       LoteDecisionRequestDTO dto) {

        LoteCuartoFrio lote = loteCuartoFrioRepository.findById(idLote)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lote no encontrado con id: " + idLote));

        if (!"PENDIENTE_DECISION".equals(lote.getEstadoDecision())) {
            throw new BusinessException(
                    "Este lote ya tiene una decisión tomada: " + lote.getEstadoDecision());
        }

        if ("ALMACENAR".equalsIgnoreCase(dto.getDecision())) {
            // ── Almacenar en cuarto frío ─────────────────────────────────────
            lote.setEstado(true);                    // disponible
            lote.setEstadoDecision("ALMACENADO");
            loteCuartoFrioRepository.save(lote);

        } else if ("DESPACHAR".equalsIgnoreCase(dto.getDecision())) {
            // ── Despachar de inmediato ───────────────────────────────────────
            if (dto.getTipoDestino() == null || dto.getTipoDestino().isBlank()) {
                throw new BusinessException("Debe indicar el tipo de destino: CLIENTE o PUNTO_VENTA");
            }
            if (dto.getDestinoCiudad() == null || dto.getDestinoCiudad().isBlank()) {
                throw new BusinessException("Debe indicar la ciudad de destino");
            }

            // Crear el envío con el mismo proceso de Logística: genera el
            // código de guía, registra el lote en detalle_envio_lote con sus
            // kilos, lo marca DESPACHADO y deja el envío en PREPARADO.
            // EnvioService solo acepta lotes ALMACENADOS, así que primero se
            // ingresa el lote al cuarto frío dentro de la misma transacción.
            lote.setEstado(true);
            lote.setEstadoDecision("ALMACENADO");
            loteCuartoFrioRepository.save(lote);

            EnvioRequestDTO envioDto = new EnvioRequestDTO();
            envioDto.setTipoDestino(dto.getTipoDestino());
            envioDto.setDestinoCiudad(dto.getDestinoCiudad());
            envioDto.setIdCliente(dto.getIdCliente());
            envioDto.setIdPunto(dto.getIdPunto());
            envioDto.setObservaciones(dto.getObservaciones());
            envioDto.setIdLotes(List.of(lote.getIdLote()));
            envioService.crear(envioDto);

            lote = loteCuartoFrioRepository.findById(idLote).orElseThrow();

        } else {
            throw new BusinessException("Decisión inválida. Use ALMACENAR o DESPACHAR");
        }

        return mapToDTO(lote);
    }

    // ── Mapper ────────────────────────────────────────────────────────────────

    private LoteCuartoFrioResponseDTO mapToDTO(LoteCuartoFrio lote) {
        String nombreProductor = "";
        Integer idRecepcion    = null;

        if (lote.getRecepcion() != null) {
            idRecepcion = lote.getRecepcion().getIdRecepcion();
            if (lote.getRecepcion().getProductor() != null) {
                var p = lote.getRecepcion().getProductor();
                nombreProductor = p.getNombre1() + " " + p.getApellido1();
            }
        }

        return LoteCuartoFrioResponseDTO.builder()
                .idLote(lote.getIdLote())
                .codigoLote(lote.getCodigoLote())
                .fechaIngreso(lote.getFechaIngreso())
                .kilos(lote.getKilos())
                .estado(lote.getEstado())
                .estadoDecision(lote.getEstadoDecision())
                .idRecepcion(idRecepcion)
                .nombreProductor(nombreProductor)
                .idEnvio(lote.getEnvio() != null ? lote.getEnvio().getIdEnvio() : null)
                .build();
    }
}