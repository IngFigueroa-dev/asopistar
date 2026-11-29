package com.config.spring.asopistar.asopistar_backend.controller;

import com.config.spring.asopistar.asopistar_backend.dto.request.TurnoPescaRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.TurnoPescaResponseDTO;
import com.config.spring.asopistar.asopistar_backend.entity.Usuario;
import com.config.spring.asopistar.asopistar_backend.repository.ProductorRepository;
import com.config.spring.asopistar.asopistar_backend.service.TurnoPescaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/turnos-pesca")
@RequiredArgsConstructor
public class TurnoPescaController {

    private final TurnoPescaService   turnoPescaService;
    private final ProductorRepository productorRepository;

    // ── Control de acceso para ROLE_PRODUCTOR ────────────────────────────────
    // Un productor solo puede ver y crear sus propios turnos, y no puede
    // cambiar estados. Para los demás roles estos métodos no filtran nada.

    /** Devuelve el id del productor si el usuario actual es PRODUCTOR; si no, null. */
    private Integer idProductorActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream()
                .noneMatch(a -> "ROLE_PRODUCTOR".equals(a.getAuthority()))) {
            return null;
        }
        if (!(auth.getPrincipal() instanceof Usuario usuario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }
        return productorRepository.findByUsuarioIdUsuario(usuario.getIdUsuario())
            .map(p -> p.getIdProductor())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Tu usuario no está asociado a ningún productor"));
    }

    private List<TurnoPescaResponseDTO> soloPropios(List<TurnoPescaResponseDTO> turnos) {
        Integer propio = idProductorActual();
        if (propio == null) return turnos;
        return turnos.stream()
            .filter(t -> propio.equals(t.getIdProductor()))
            .collect(Collectors.toList());
    }

    private void exigirPropio(Integer idProductor) {
        Integer propio = idProductorActual();
        if (propio != null && !propio.equals(idProductor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No puedes consultar ni registrar turnos de otro productor");
        }
    }

    // GET /turnos-pesca
    @GetMapping
    public ResponseEntity<List<TurnoPescaResponseDTO>> listarTodos() {
        return ResponseEntity.ok(soloPropios(turnoPescaService.listarTodos()));
    }

    // GET /turnos-pesca/pendientes
    @GetMapping("/pendientes")
    public ResponseEntity<List<TurnoPescaResponseDTO>> listarPendientes() {
        return ResponseEntity.ok(soloPropios(turnoPescaService.listarPendientes()));
    }

    // GET /turnos-pesca/emergencias
    @GetMapping("/emergencias")
    public ResponseEntity<List<TurnoPescaResponseDTO>> listarEmergencias() {
        return ResponseEntity.ok(soloPropios(turnoPescaService.listarEmergencias()));
    }

    // GET /turnos-pesca/agenda?fecha=2025-05-01
    @GetMapping("/agenda")
    public ResponseEntity<List<TurnoPescaResponseDTO>> agendaDelDia(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha) {
        return ResponseEntity.ok(soloPropios(turnoPescaService.agendaDelDia(fecha)));
    }

    // GET /turnos-pesca/ordenados
    @GetMapping("/ordenados")
    public ResponseEntity<List<TurnoPescaResponseDTO>> listarOrdenados() {
        return ResponseEntity.ok(soloPropios(turnoPescaService.listarOrdenadosPorPrioridad()));
    }

    // ── NUEVO: GET /turnos-pesca/productor/{idProductor} ─────────────────────
    // Devuelve solo los turnos del productor indicado, ordenados por prioridad.
    // Usado por el frontend cuando el usuario tiene ROLE_PRODUCTOR.
    @GetMapping("/productor/{idProductor}")
    public ResponseEntity<List<TurnoPescaResponseDTO>> listarPorProductor(
            @PathVariable Integer idProductor) {
        exigirPropio(idProductor);
        return ResponseEntity.ok(turnoPescaService.listarPorProductor(idProductor));
    }

    // GET /turnos-pesca/{id}
    @GetMapping("/{id}")
    public ResponseEntity<TurnoPescaResponseDTO> buscarPorId(
            @PathVariable Integer id) {
        TurnoPescaResponseDTO turno = turnoPescaService.buscarPorId(id);
        exigirPropio(turno.getIdProductor());
        return ResponseEntity.ok(turno);
    }

    // POST /turnos-pesca
    @PostMapping
    public ResponseEntity<TurnoPescaResponseDTO> crear(
            @Valid @RequestBody TurnoPescaRequestDTO dto) {
        exigirPropio(dto.getIdProductor());
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(turnoPescaService.crear(dto));
    }

    // PATCH /turnos-pesca/{id}/estado?nuevoEstado=CONFIRMADO
    @PatchMapping("/{id}/estado")
    public ResponseEntity<TurnoPescaResponseDTO> cambiarEstado(
            @PathVariable Integer id,
            @RequestParam String nuevoEstado) {
        if (idProductorActual() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Un productor no puede cambiar el estado de un turno");
        }
        return ResponseEntity.ok(
            turnoPescaService.cambiarEstado(id, nuevoEstado));
    }
}
