package com.config.spring.asopistar.asopistar_backend.service;

import com.config.spring.asopistar.asopistar_backend.dto.request.MortalidadSiembraRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.CausaMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MortalidadSiembraResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.ResumenMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.RiesgoMortalidadDTO;

import java.util.List;

public interface MortalidadSiembraService {
    List<CausaMortalidadDTO> listarCausas();
    List<MortalidadSiembraResponseDTO> listarPorSiembra(Integer idSiembra);
    /** Resumen por siembra. Si idProductor no es null, solo las de ese productor. */
    List<ResumenMortalidadDTO> resumen(Integer idProductor);
    MortalidadSiembraResponseDTO crear(MortalidadSiembraRequestDTO dto);
    MortalidadSiembraResponseDTO buscarPorId(Integer id);
    void eliminar(Integer id);
    RiesgoMortalidadDTO evaluarRiesgo(Integer idSiembra);
    RiesgoMortalidadDTO analizarConIa(Integer idSiembra);
}
