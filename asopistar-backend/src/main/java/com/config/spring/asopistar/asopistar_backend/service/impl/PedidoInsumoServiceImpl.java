package com.config.spring.asopistar.asopistar_backend.service.impl;

import com.config.spring.asopistar.asopistar_backend.dto.request.DetalleVentaInsumoRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.request.PedidoInsumoRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.request.VentaInsumoRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.DetalleVentaInsumoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MetodoPagoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.PedidoInsumoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.VentaInsumoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.entity.*;
import com.config.spring.asopistar.asopistar_backend.exception.BusinessException;
import com.config.spring.asopistar.asopistar_backend.exception.ResourceNotFoundException;
import com.config.spring.asopistar.asopistar_backend.repository.*;
import com.config.spring.asopistar.asopistar_backend.security.AccesoProductor;
import com.config.spring.asopistar.asopistar_backend.service.PedidoInsumoService;
import com.config.spring.asopistar.asopistar_backend.service.VentaInsumoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Compra en línea de insumos (compra directa, sin aprobación).
 *
 * El PRODUCTOR confirma su carrito y en la misma transacción se registra la
 * venta con VentaInsumoService (valida y descuenta stock y deja el movimiento
 * SALIDA/VENTA). La venta queda PENDIENTE (contado) o CREDITO, y la contadora
 * o el vendedor la marcan PAGADO como cualquier otra venta. El pedido queda
 * POR_ENTREGAR hasta que el VENDEDOR_INSUMOS (o el admin) lo marca ENTREGADO.
 */
@Service
@RequiredArgsConstructor
public class PedidoInsumoServiceImpl implements PedidoInsumoService {

    public static final String POR_ENTREGAR = "POR_ENTREGAR";
    public static final String ENTREGADO    = "ENTREGADO";

    private final PedidoInsumoRepository pedidoRepository;
    private final ProductorRepository    productorRepository;
    private final MetodoPagoRepository   metodoPagoRepository;
    private final UsuarioRepository      usuarioRepository;
    private final VentaInsumoRepository  ventaInsumoRepository;
    private final VentaInsumoService     ventaInsumoService;
    private final AccesoProductor        accesoProductor;

    // ── Consultas ─────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PedidoInsumoResponseDTO> listar() {
        Integer propio = accesoProductor.idProductorActual();
        List<PedidoInsumo> pedidos = propio != null
                ? pedidoRepository.findByProductorIdProductorOrderByFechaPedidoDesc(propio)
                : pedidoRepository.findAllByOrderByFechaPedidoDesc();
        return pedidos.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PedidoInsumoResponseDTO buscarPorId(Integer id) {
        PedidoInsumo pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id));
        accesoProductor.exigirPropio(pedido.getProductor().getIdProductor());
        return toResponse(pedido);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> resumen() {
        Integer propio = accesoProductor.idProductorActual();
        Map<String, Long> r = new LinkedHashMap<>();
        for (String e : List.of(POR_ENTREGAR, ENTREGADO)) {
            r.put(e, propio != null
                    ? pedidoRepository.countByProductorIdProductorAndEstado(propio, e)
                    : pedidoRepository.countByEstado(e));
        }
        return r;
    }

    /** Métodos de pago activos, sin repetir nombres que solo cambian en mayúsculas. */
    @Override
    @Transactional(readOnly = true)
    public List<MetodoPagoResponseDTO> metodosPago() {
        Map<String, MetodoPago> unicos = new LinkedHashMap<>();
        metodoPagoRepository.findByEstado("ACTIVO").stream()
                .sorted(Comparator.comparing(MetodoPago::getIdMetodoPago))
                .forEach(m -> unicos.putIfAbsent(m.getNombre().trim().toUpperCase(), m));
        return unicos.values().stream()
                .map(m -> MetodoPagoResponseDTO.builder()
                        .idMetodoPago(m.getIdMetodoPago())
                        .nombre(m.getNombre())
                        .descripcion(m.getDescripcion())
                        .estado(m.getEstado())
                        .build())
                .collect(Collectors.toList());
    }

    // ── Productor: comprar ────────────────────────────────────

    @Override
    @Transactional
    public PedidoInsumoResponseDTO comprar(PedidoInsumoRequestDTO dto) {
        Integer idProductor = accesoProductor.idProductorActual();
        if (idProductor == null) {
            throw new BusinessException("Solo un productor puede comprar en línea.");
        }
        Productor productor = productorRepository.findById(idProductor)
                .orElseThrow(() -> new ResourceNotFoundException("Productor no encontrado: " + idProductor));
        if (Boolean.FALSE.equals(productor.getActivo())) {
            throw new BusinessException("Su perfil de productor está inactivo. Comuníquese con la asociación.");
        }

        MetodoPago metodo = null;
        if ("CONTADO".equals(dto.getFormaPago())) {
            if (dto.getIdMetodoPago() == null) {
                throw new BusinessException("Seleccione el método de pago.");
            }
            metodo = metodoPagoRepository.findById(dto.getIdMetodoPago())
                    .filter(m -> "ACTIVO".equals(m.getEstado()))
                    .orElseThrow(() -> new BusinessException("El método de pago no existe o no está activo."));
        }

        // Une líneas repetidas del mismo insumo para validar el stock sobre el total pedido
        Map<Integer, Integer> cantidades = new LinkedHashMap<>();
        for (DetalleVentaInsumoRequestDTO it : dto.getItems()) {
            cantidades.merge(it.getIdInsumo(), it.getCantidad(), Integer::sum);
        }

        // La venta valida estado y stock, toma el precio del insumo, descuenta y deja el movimiento
        VentaInsumoResponseDTO venta = ventaInsumoService.registrar(VentaInsumoRequestDTO.builder()
                .idProductor(idProductor)
                .estadoPagado("CREDITO".equals(dto.getFormaPago()) ? "CREDITO" : "PENDIENTE")
                .items(cantidades.entrySet().stream()
                        .map(e -> new DetalleVentaInsumoRequestDTO(e.getKey(), e.getValue()))
                        .collect(Collectors.toList()))
                .build());

        PedidoInsumo pedido = pedidoRepository.save(PedidoInsumo.builder()
                .fechaPedido(LocalDateTime.now())
                .estado(POR_ENTREGAR)
                .formaPago(dto.getFormaPago())
                .metodoPago(metodo)
                .observacion(limpiar(dto.getObservacion()))
                .productor(productor)
                .ventaInsumo(ventaInsumoRepository.getReferenceById(venta.getIdVentaInsumo()))
                .build());

        return toResponse(pedido, venta);
    }

    // ── Vendedor de insumos / admin: entregar ─────────────────

    @Override
    @Transactional
    public PedidoInsumoResponseDTO entregar(Integer id) {
        PedidoInsumo pedido = pedidoRepository.findByIdParaActualizar(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id));
        if (!POR_ENTREGAR.equals(pedido.getEstado())) {
            throw new BusinessException("El pedido #" + id + " ya fue entregado.");
        }
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado: " + email));
        pedido.setEstado(ENTREGADO);
        pedido.setFechaEntrega(LocalDateTime.now());
        pedido.setUsuarioEntrega(usuario);
        return toResponse(pedidoRepository.save(pedido));
    }

    // ── Helpers ───────────────────────────────────────────────

    private static String limpiar(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private PedidoInsumoResponseDTO toResponse(PedidoInsumo p) {
        return toResponse(p, ventaInsumoService.buscarPorId(p.getVentaInsumo().getIdVentaInsumo()));
    }

    private PedidoInsumoResponseDTO toResponse(PedidoInsumo p, VentaInsumoResponseDTO venta) {
        Productor prod = p.getProductor();
        Usuario entrega = p.getUsuarioEntrega();
        List<DetalleVentaInsumoResponseDTO> items = venta.getItems() != null ? venta.getItems() : List.of();
        return PedidoInsumoResponseDTO.builder()
                .idPedidoInsumo(p.getIdPedidoInsumo())
                .fechaPedido(p.getFechaPedido())
                .estado(p.getEstado())
                .formaPago(p.getFormaPago())
                .idMetodoPago(p.getMetodoPago() != null ? p.getMetodoPago().getIdMetodoPago() : null)
                .nombreMetodoPago(p.getMetodoPago() != null ? p.getMetodoPago().getNombre() : null)
                .observacion(p.getObservacion())
                .fechaEntrega(p.getFechaEntrega())
                .nombreUsuarioEntrega(entrega != null ? entrega.getNombre1() + " " + entrega.getApellido1() : null)
                .idProductor(prod.getIdProductor())
                .nombreProductor(prod.getNombre1() + " " + prod.getApellido1())
                .telefonoProductor(prod.getTelefono())
                .idVentaInsumo(venta.getIdVentaInsumo())
                .total(venta.getTotal())
                .estadoPagado(venta.getEstadoPagado())
                .items(items.stream()
                        .sorted(Comparator.comparing(DetalleVentaInsumoResponseDTO::getIdDetalleVenta))
                        .collect(Collectors.toList()))
                .build();
    }
}
