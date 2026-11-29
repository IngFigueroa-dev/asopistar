package com.config.spring.asopistar.asopistar_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Registro de peces muertos en una siembra: cuántos, cuándo y por qué causa.
 * Lo registra el productor dueño de la siembra o el biólogo en su visita.
 * Con estos registros se calcula la tasa de mortalidad de cada siembra.
 */
@Entity
@Table(name = "mortalidad_siembra", schema = "negocio")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MortalidadSiembra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_mortalidad")
    private Integer idMortalidad;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    /** Código del catálogo CausaMortalidad (BAJO_OXIGENO, ENFERMEDAD, ..., OTRA). */
    @Column(name = "causa", length = 30, nullable = false)
    private String causa;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_siembra", nullable = false)
    private Siembra siembra;

    /** Usuario que hizo el registro (productor o biólogo). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrado_por")
    private Usuario registradoPor;
}
