package com.config.spring.asopistar.asopistar_backend.repository;

import com.config.spring.asopistar.asopistar_backend.entity.PedidoInsumo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PedidoInsumoRepository extends JpaRepository<PedidoInsumo, Integer> {

    List<PedidoInsumo> findAllByOrderByFechaPedidoDesc();

    List<PedidoInsumo> findByProductorIdProductorOrderByFechaPedidoDesc(Integer idProductor);

    long countByEstado(String estado);

    long countByProductorIdProductorAndEstado(Integer idProductor, String estado);

    /** Bloquea la fila para que dos personas no entreguen el mismo pedido a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PedidoInsumo p WHERE p.idPedidoInsumo = :id")
    Optional<PedidoInsumo> findByIdParaActualizar(@Param("id") Integer id);
}
