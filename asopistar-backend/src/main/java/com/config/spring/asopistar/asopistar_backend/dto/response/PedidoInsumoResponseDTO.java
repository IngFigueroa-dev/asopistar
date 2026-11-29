package com.config.spring.asopistar.asopistar_backend.dto.response;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class PedidoInsumoResponseDTO {
    private Integer       idPedidoInsumo;
    private LocalDateTime fechaPedido;
    /** POR_ENTREGAR | ENTREGADO */
    private String        estado;
    /** CONTADO | CREDITO */
    private String        formaPago;
    private Integer       idMetodoPago;
    private String        nombreMetodoPago;
    private String        observacion;
    private LocalDateTime fechaEntrega;
    private String        nombreUsuarioEntrega;
    private Integer       idProductor;
    private String        nombreProductor;
    private String        telefonoProductor;
    private Integer       idVentaInsumo;
    private BigDecimal    total;
    /** PAGADO | PENDIENTE | CREDITO (de la venta) */
    private String        estadoPagado;
    private List<DetalleVentaInsumoResponseDTO> items;
}
