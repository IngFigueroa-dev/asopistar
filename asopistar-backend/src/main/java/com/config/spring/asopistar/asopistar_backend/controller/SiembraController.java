package com.config.spring.asopistar.asopistar_backend.controller;

import com.config.spring.asopistar.asopistar_backend.dto.request.SiembraRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.SiembraResponseDTO;
import com.config.spring.asopistar.asopistar_backend.service.SiembraService;
import com.config.spring.asopistar.asopistar_backend.security.AccesoProductor;
import com.config.spring.asopistar.asopistar_backend.service.EstanqueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
 
@RestController
@RequestMapping("/siembras")
@RequiredArgsConstructor
public class SiembraController {
 
    private final SiembraService siembraService;
    private final AccesoProductor accesoProductor;
    private final EstanqueService estanqueService;
 
    // GET /siembras
    @GetMapping
    public ResponseEntity<List<SiembraResponseDTO>> listarTodos() {
        return ResponseEntity.ok(accesoProductor.soloPropios(
            siembraService.listarTodos(), SiembraResponseDTO::getIdProductor));
    }
 
    // GET /siembras/activas
    @GetMapping("/activas")
    public ResponseEntity<List<SiembraResponseDTO>> listarActivas() {
        return ResponseEntity.ok(accesoProductor.soloPropios(
            siembraService.listarActivas(), SiembraResponseDTO::getIdProductor));
    }
 
    // GET /siembras/listas-para-cosechar
    @GetMapping("/listas-para-cosechar")
    public ResponseEntity<List<SiembraResponseDTO>> listarListasParaCosechar() {
        return ResponseEntity.ok(accesoProductor.soloPropios(
            siembraService.listarListasParaCosechar(), SiembraResponseDTO::getIdProductor));
    }
 
    // GET /siembras/{id}
    @GetMapping("/{id}")
    public ResponseEntity<SiembraResponseDTO> buscarPorId(
            @PathVariable Integer id) {
        SiembraResponseDTO siembra = siembraService.buscarPorId(id);
        accesoProductor.exigirPropio(siembra.getIdProductor());
        return ResponseEntity.ok(siembra);
    }
 
    // POST /siembras
    @PostMapping
    public ResponseEntity<SiembraResponseDTO> crear(
            @Valid @RequestBody SiembraRequestDTO dto) {
        // Un productor solo puede sembrar en sus propios estanques
        if (accesoProductor.idProductorActual() != null && dto.getIdEstanque() != null) {
            accesoProductor.exigirPropio(
                estanqueService.buscarPorId(dto.getIdEstanque()).getIdProductor());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(siembraService.crear(dto));
    }
 
    // PUT /siembras/{id}
    @PutMapping("/{id}")
    public ResponseEntity<SiembraResponseDTO> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody SiembraRequestDTO dto) {
        return ResponseEntity.ok(siembraService.actualizar(id, dto));
    }
}
