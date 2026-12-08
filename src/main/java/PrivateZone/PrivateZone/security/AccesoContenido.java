package PrivateZone.PrivateZone.security;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

// quién gestiona promociones y galería desde el portal: administración, supervisión y recepción
public final class AccesoContenido {

    private static final List<String> ROLES = List.of(Permisos.ADMIN, Permisos.SUPERVISOR, Permisos.RECEPCIONISTA);

    private AccesoContenido() {
    }

    public static boolean puedeGestionar(Authentication autenticacion) {
        if (autenticacion == null) {
            return false;
        }
        for (GrantedAuthority a : autenticacion.getAuthorities()) {
            for (String rol : ROLES) {
                if ((ColaboradorUserDetailsService.PREFIJO_ROL + rol).equals(a.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }
}
