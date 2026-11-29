package com.config.spring.asopistar.asopistar_backend.repository;

import com.config.spring.asopistar.asopistar_backend.entity.MortalidadSiembra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MortalidadSiembraRepository extends JpaRepository<MortalidadSiembra, Integer> {

    List<MortalidadSiembra> findBySiembraIdSiembraOrderByFechaDescIdMortalidadDesc(Integer idSiembra);

    /** Total de peces muertos registrados en una siembra. */
    @Query("SELECT COALESCE(SUM(m.cantidad), 0) FROM MortalidadSiembra m WHERE m.siembra.idSiembra = :idSiembra")
    Long sumCantidadPorSiembra(@Param("idSiembra") Integer idSiembra);

    /**
     * Total de muertes por siembra: cada fila es [idSiembra, suma].
     * Se usa para calcular la tasa de todas las siembras con una sola consulta.
     */
    @Query("SELECT m.siembra.idSiembra, SUM(m.cantidad) FROM MortalidadSiembra m GROUP BY m.siembra.idSiembra")
    List<Object[]> sumCantidadAgrupadoPorSiembra();

    /** Muertes registradas desde una fecha (incluida). */
    @Query("SELECT COALESCE(SUM(m.cantidad), 0) FROM MortalidadSiembra m WHERE m.fecha >= :desde")
    Long sumCantidadDesde(@Param("desde") LocalDate desde);

    /** Muertes de las siembras en un estado (EN_CURSO, COSECHADO o PERDIDO). */
    @Query("SELECT COALESCE(SUM(m.cantidad), 0) FROM MortalidadSiembra m WHERE m.siembra.estado = :estado")
    Long sumCantidadPorEstadoSiembra(@Param("estado") String estado);

    /** Muertes por causa desde una fecha: cada fila es [causa, suma], de mayor a menor. */
    @Query("""
        SELECT m.causa, SUM(m.cantidad) FROM MortalidadSiembra m
        WHERE m.fecha >= :desde
        GROUP BY m.causa ORDER BY SUM(m.cantidad) DESC
        """)
    List<Object[]> sumPorCausaDesde(@Param("desde") LocalDate desde);
}
