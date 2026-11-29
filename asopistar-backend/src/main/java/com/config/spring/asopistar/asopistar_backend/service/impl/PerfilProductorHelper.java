package com.config.spring.asopistar.asopistar_backend.service.impl;

import com.config.spring.asopistar.asopistar_backend.entity.Productor;
import com.config.spring.asopistar.asopistar_backend.entity.Usuario;
import com.config.spring.asopistar.asopistar_backend.exception.BusinessException;
import com.config.spring.asopistar.asopistar_backend.repository.ProductorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Crea el perfil de Productor de un usuario cuando su rol es PRODUCTOR.
 *
 * Se usa al aprobar una solicitud (normal o manual) y al cambiar el rol de un
 * usuario. Sin este perfil, el usuario entra con rol PRODUCTOR pero el login
 * no encuentra su idProductor y las pantallas "Mi Producción" y "Mis Turnos"
 * quedan vacías.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PerfilProductorHelper {

    private final ProductorRepository productorRepository;

    /** Crea el perfil si el rol del usuario es PRODUCTOR y todavía no lo tiene. */
    public void asegurarPerfilSiEsProductor(Usuario u) {
        if (u.getRol() == null || !"PRODUCTOR".equalsIgnoreCase(u.getRol().getNombre())) {
            return;
        }
        if (productorRepository.existsByUsuarioIdUsuario(u.getIdUsuario())) {
            return;
        }
        if (u.getDocumento() != null && productorRepository.existsByDocumento(u.getDocumento())) {
            throw new BusinessException(
                "Ya existe un productor con el documento " + u.getDocumento()
                + " asociado a otra cuenta. Revise el módulo Productores antes de aprobar.");
        }

        Productor productor = Productor.builder()
            .nombre1(u.getNombre1())
            .nombre2(u.getNombre2())
            .apellido1(u.getApellido1())
            .apellido2(u.getApellido2())
            .documento(u.getDocumento())
            .telefono(u.getTelefono())
            .fechaIngreso(LocalDate.now())
            .fechaNacimiento(u.getFechaNacimiento() != null ? u.getFechaNacimiento() : LocalDate.now())
            .cantidadHijos(u.getCantidadHijos() != null ? u.getCantidadHijos() : 0)
            .activo(true)
            .direccion(u.getDireccion() != null ? u.getDireccion() : "")
            .usuario(u)
            .build();

        productorRepository.save(productor);
        log.info("Perfil de productor creado para el usuario {}", u.getEmail());
    }
}
