package com.config.spring.asopistar.asopistar_backend.security;

import com.config.spring.asopistar.asopistar_backend.entity.Usuario;
import com.config.spring.asopistar.asopistar_backend.repository.ProductorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Control de acceso para ROLE_PRODUCTOR: un productor solo puede consultar
 * y registrar sus propios datos (siembras, estanques, seguimientos, compras
 * de insumos y su perfil). Para los demás roles estos métodos no filtran nada.
 */
@Component
@RequiredArgsConstructor
public class AccesoProductor {

    private final ProductorRepository productorRepository;

    /** Devuelve el id del productor si el usuario actual es PRODUCTOR; si no, null. */
    public Integer idProductorActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream()
                .noneMatch(a -> "ROLE_PRODUCTOR".equals(a.getAuthority()))) {
            return null;
        }
        if (!(auth.getPrincipal() instanceof Usuario usuario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }
        return productorRepository.findByUsuarioIdUsuario(usuario.getIdUsuario())
            .map(p -> p.getIdProductor())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Tu usuario no está asociado a ningún productor"));
    }

    /** Si el usuario es PRODUCTOR deja solo los elementos que le pertenecen. */
    public <T> List<T> soloPropios(List<T> lista, Function<T, Integer> idProductorDe) {
        Integer propio = idProductorActual();
        if (propio == null) return lista;
        return lista.stream()
            .filter(x -> propio.equals(idProductorDe.apply(x)))
            .collect(Collectors.toList());
    }

    /** Si el usuario es PRODUCTOR y el dato es de otro productor, responde 403. */
    public void exigirPropio(Integer idProductor) {
        Integer propio = idProductorActual();
        if (propio != null && !propio.equals(idProductor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No puedes consultar ni registrar datos de otro productor");
        }
    }
}
