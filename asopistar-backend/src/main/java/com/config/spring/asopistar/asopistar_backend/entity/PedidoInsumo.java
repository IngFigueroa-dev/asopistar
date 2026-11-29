package com.config.spring.asopistar.asopistar_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Compra en línea de insumos hecha por un productor.
 * Al confirmarla se registra de inmediato la VentaInsumo (descuenta stock y
 * deja el movimiento SALIDA/VENTA); este registro guarda cómo piensa pagar
 * y el estado de la entrega: POR_ENTREGAR -> ENTREGADO.
 * Los productos, cantidades y total están en la venta asociada.
 */
@Entity
@Table(name = "pedido_insumo", schema = "negocio")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class PedidoInsumo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido_insumo")
    private Integer idPedidoInsumo;

    @Column(name = "fecha_pedido", nullable = false)
    private LocalDateTime fechaPedido;

    /** POR_ENTREGAR | ENTREGADO */
    @Column(name = "estado", length = 20, nullable = false)
    private String estado;

    /** CONTADO | CREDITO */
    @Column(name = "forma_pago", length = 20, nullable = false)
    private String formaPago;

    /** Método con el que dice que pagará (solo CONTADO). Es una referencia: el cobro lo registra la contadora. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_metodo_pago")
    private MetodoPago metodoPago;

    @Column(name = "observacion", length = 250)
    private String observacion;

    @Column(name = "fecha_entrega")
    private LocalDateTime fechaEntrega;

    /** Usuario (vendedor o admin) que entregó el pedido. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_entrega")
    private Usuario usuarioEntrega;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_productor", nullable = false)
    private Productor productor;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_venta_insumo", nullable = false, unique = true)
    private VentaInsumo ventaInsumo;
}
