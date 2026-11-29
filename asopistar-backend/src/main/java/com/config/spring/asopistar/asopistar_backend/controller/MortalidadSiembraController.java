package com.config.spring.asopistar.asopistar_backend.controller;

import com.config.spring.asopistar.asopistar_backend.dto.request.MortalidadSiembraRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.CausaMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MortalidadSiembraResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.ResumenMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.RiesgoMortalidadDTO;
import com.config.spring.asopistar.asopistar_backend.security.AccesoProductor;
import com.config.spring.asopistar.asopistar_backend.service.MortalidadSiembraService;
import com.config.spring.asopistar.asopistar_backend.service.SiembraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Mortalidad de peces por siembra.
 * Registran: el PRODUCTOR (solo en sus siembras), el BIÓLOGO y el ADMINISTRADOR.
 * Consultan además el gerente de planta y la secretaría.
 */
@RestController
@RequestMapping("/mortalidades")
@RequiredArgsConstructor
public class MortalidadSiembraController {

    private static final String LEER = """
        hasAnyAuthority('ROLE_ADMINISTRADOR_GENERAL','ROLE_BIOLOGO','ROLE_GERENTE_PLANTA',
                        'ROLE_SECRETARIA','ROLE_PRODUCTOR')
        """;
    private static final String REGISTRAR = """
        hasAnyAuthority('ROLE_ADMINISTRADOR_GENERAL','ROLE_BIOLOGO','ROLE_PRODUCTOR')
        """;

    private final MortalidadSiembraService mortalidadService;
    private final SiembraService siembraService;
    private final AccesoProductor accesoProductor;

    /** Un productor solo puede ver y registrar mortalidad de sus propias siembras. */
    private void exigirSiembraPropia(Integer idSiembra) {
        if (accesoProductor.idProductorActual() == null) return;
        accesoProductor.exigirPropio(siembraService.buscarPorId(idSiembra).getIdProductor());
    }

    // GET /mortalidades/causas
    @GetMapping("/causas")
    @PreAuthorize(LEER)
    public ResponseEntity<List<CausaMortalidadDTO>> causas() {
        return ResponseEntity.ok(mortalidadService.listarCausas());
    }

    // GET /mortalidades/resumen  → tasa por siembra (el productor solo ve las suyas)
    @GetMapping("/resumen")
    @PreAuthorize(LEER)
    public ResponseEntity<List<ResumenMortalidadDTO>> resumen() {
        return ResponseEntity.ok(mortalidadService.resumen(accesoProductor.idProductorActual()));
    }

    // GET /mortalidades/siembra/{idSiembra}
    @GetMapping("/siembra/{idSiembra}")
    @PreAuthorize(LEER)
    public ResponseEntity<List<MortalidadSiembraResponseDTO>> listarPorSiembra(@PathVariable Integer idSiembra) {
        exigirSiembraPropia(idSiembra);
        return ResponseEntity.ok(mortalidadService.listarPorSiembra(idSiembra));
    }

    // GET /mortalidades/siembra/{idSiembra}/riesgo  → riesgo por reglas (gratis)
    @GetMapping("/siembra/{idSiembra}/riesgo")
    @PreAuthorize(LEER)
    public ResponseEntity<RiesgoMortalidadDTO> riesgo(@PathVariable Integer idSiembra) {
        exigirSiembraPropia(idSiembra);
        return ResponseEntity.ok(mortalidadService.evaluarRiesgo(idSiembra));
    }

    // POST /mortalidades/siembra/{idSiembra}/analisis-ia  → riesgo + explicación de Gemini
    @PostMapping("/siembra/{idSiembra}/analisis-ia")
    @PreAuthorize(LEER)
    public ResponseEntity<RiesgoMortalidadDTO> analisisIa(@PathVariable Integer idSiembra) {
        exigirSiembraPropia(idSiembra);
        return ResponseEntity.ok(mortalidadService.analizarConIa(idSiembra));
    }

    // POST /mortalidades
    @PostMapping
    @PreAuthorize(REGISTRAR)
    public ResponseEntity<MortalidadSiembraResponseDTO> crear(@Valid @RequestBody MortalidadSiembraRequestDTO dto) {
        exigirSiembraPropia(dto.getIdSiembra());
        return ResponseEntity.status(HttpStatus.CREATED).body(mortalidadService.crear(dto));
    }

    // DELETE /mortalidades/{id}  → corregir un registro equivocado
    @DeleteMapping("/{id}")
    @PreAuthorize(REGISTRAR)
    public ResponseEntity<Map<String, String>> eliminar(@PathVariable Integer id) {
        exigirSiembraPropia(mortalidadService.buscarPorId(id).getIdSiembra());
        mortalidadService.eliminar(id);
        return ResponseEntity.ok(Map.of("message", "Registro de mortalidad eliminado"));
    }
}
