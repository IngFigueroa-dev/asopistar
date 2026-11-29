package com.config.spring.asopistar.asopistar_backend.controller;

import com.config.spring.asopistar.asopistar_backend.dto.request.PedidoInsumoRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MetodoPagoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.PedidoInsumoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.service.PedidoInsumoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Pedidos en línea de insumos. Los permisos por rol están en SecurityConfig;
 * el filtro "solo lo propio" del productor se aplica en el servicio.
 */
@RestController
@RequestMapping("/pedidos-insumo")
@RequiredArgsConstructor
public class PedidoInsumoController {

    private final PedidoInsumoService pedidoService;

    /** Productor: sus compras. Vendedor, contadora y admin: todas. */
    @GetMapping
    public ResponseEntity<List<PedidoInsumoResponseDTO>> listar() {
        return ResponseEntity.ok(pedidoService.listar());
    }

    /** Conteo por estado (para el contador de pendientes). */
    @GetMapping("/resumen")
    public ResponseEntity<Map<String, Long>> resumen() {
        return ResponseEntity.ok(pedidoService.resumen());
    }

    /** Métodos de pago activos para el formulario del carrito. */
    @GetMapping("/metodos-pago")
    public ResponseEntity<List<MetodoPagoResponseDTO>> metodosPago() {
        return ResponseEntity.ok(pedidoService.metodosPago());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoInsumoResponseDTO> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(pedidoService.buscarPorId(id));
    }

    /** Productor: confirma el carrito. Registra la venta y descuenta el stock de inmediato. */
    @PostMapping
    public ResponseEntity<PedidoInsumoResponseDTO> comprar(@Valid @RequestBody PedidoInsumoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.comprar(dto));
    }

    /** Vendedor de insumos o admin: el productor recogió los productos. */
    @PatchMapping("/{id}/entregar")
    public ResponseEntity<PedidoInsumoResponseDTO> entregar(@PathVariable Integer id) {
        return ResponseEntity.ok(pedidoService.entregar(id));
    }
}
