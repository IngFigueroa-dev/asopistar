package com.config.spring.asopistar.asopistar_backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;
import java.util.List;

/**
 * Compra en línea del productor (carrito). El productor se toma del usuario
 * autenticado y el precio siempre del insumo, nunca del cliente.
 */
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class PedidoInsumoRequestDTO {

    @NotBlank(message = "La forma de pago es obligatoria")
    @Pattern(regexp = "CONTADO|CREDITO", message = "La forma de pago debe ser CONTADO o CREDITO")
    private String formaPago;

    /** Obligatorio cuando la forma de pago es CONTADO. */
    private Integer idMetodoPago;

    @Size(max = 250, message = "La observación admite máximo 250 caracteres")
    private String observacion;

    @NotEmpty(message = "El pedido debe tener al menos un producto")
    @Valid
    private List<DetalleVentaInsumoRequestDTO> items;
}
