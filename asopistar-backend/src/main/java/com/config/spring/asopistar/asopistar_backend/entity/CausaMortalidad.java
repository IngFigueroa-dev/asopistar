package com.config.spring.asopistar.asopistar_backend.entity;

import java.util.Arrays;

/**
 * Catálogo de causas comunes de mortalidad en piscicultura.
 * Se guarda el nombre del enum (por ejemplo "BAJO_OXIGENO") en
 * mortalidad_siembra.causa. "OTRA" exige una descripción.
 */
public enum CausaMortalidad {

    BAJO_OXIGENO("Falta de oxígeno",
        "Revise aireación y recambio de agua, sobre todo en la madrugada. Evite sobrealimentar y la sobrepoblación."),
    CALIDAD_AGUA("Mala calidad del agua (amoníaco, pH, turbidez)",
        "Mida pH y amoníaco, aumente el recambio, retire materia orgánica del fondo y reduzca el alimento mientras se normaliza."),
    TEMPERATURA("Cambio brusco de temperatura",
        "Mantenga buena profundidad y sombra parcial; aclimate los peces y evite manipularlos en las horas de más calor o frío."),
    ENFERMEDAD("Enfermedad o parásitos",
        "Aísle o retire los peces enfermos, avise al biólogo para el diagnóstico y desinfecte redes y equipos."),
    MANEJO_ESTRES("Estrés por manejo, pesca o transporte",
        "Manipule lo menos posible, use redes adecuadas y haga muestreos y traslados en horas frescas."),
    DEPREDADORES("Depredadores (aves, nutrias, serpientes)",
        "Instale mallas o cercas, revise el estanque a diario y mantenga limpios los alrededores."),
    ALIMENTACION("Problema de alimento (exceso, falta o mal estado)",
        "Ajuste la ración al peso y la biomasa, guarde el concentrado seco y no use alimento vencido o con hongos."),
    DESCONOCIDA("Causa desconocida",
        "Anote síntomas y condiciones del agua y pida una visita del biólogo para encontrar la causa."),
    OTRA("Otra causa",
        "Describa lo ocurrido para que el biólogo pueda analizarlo.");

    private final String nombre;
    private final String recomendacion;

    CausaMortalidad(String nombre, String recomendacion) {
        this.nombre = nombre;
        this.recomendacion = recomendacion;
    }

    public String getNombre() { return nombre; }
    public String getRecomendacion() { return recomendacion; }

    /** Devuelve la causa del código, o null si el código no existe. */
    public static CausaMortalidad deCodigo(String codigo) {
        if (codigo == null) return null;
        return Arrays.stream(values())
            .filter(c -> c.name().equalsIgnoreCase(codigo.trim()))
            .findFirst().orElse(null);
    }

    public static String nombreDe(String codigo) {
        CausaMortalidad c = deCodigo(codigo);
        return c != null ? c.getNombre() : codigo;
    }
}
