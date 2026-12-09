package PrivateZone.PrivateZone.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Tabla de permisos del portal: qué puede hacer cada rol. SecurityConfig la usa para proteger las rutas
 * y el menú lateral y la tabla de personal la usan para mostrar lo permitido, así que solo hay un lugar que cambiar.
 */
public final class Permisos {

    public enum Permiso { AGENDA, MENU, PROMOS, PERSONAL, REPORTES }

    public static final String ADMIN = "ADMIN";
    public static final String SUPERVISOR = "SUPERVISOR";
    public static final String BARISTA = "BARISTA";
    public static final String ESTILISTA = "ESTILISTA";
    public static final String RECEPCIONISTA = "RECEPCIONISTA";

    // permisos de cada rol, tal como están en el mockup (Colaboradores y roles)
    private static final Map<String, Set<Permiso>> POR_ROL = new LinkedHashMap<>();

    static {
        POR_ROL.put(ADMIN, EnumSet.allOf(Permiso.class));
        POR_ROL.put(SUPERVISOR, EnumSet.of(Permiso.AGENDA, Permiso.MENU, Permiso.PROMOS, Permiso.REPORTES));
        POR_ROL.put(BARISTA, EnumSet.of(Permiso.AGENDA, Permiso.MENU));
        POR_ROL.put(ESTILISTA, EnumSet.of(Permiso.AGENDA));
        POR_ROL.put(RECEPCIONISTA, EnumSet.of(Permiso.AGENDA, Permiso.PROMOS, Permiso.REPORTES));
    }

    private Permisos() {
    }

    public static Set<Permiso> de(String codigoRol) {
        Set<Permiso> permisos = POR_ROL.get(codigoRol);
        return permisos == null ? EnumSet.noneOf(Permiso.class) : permisos;
    }

    // nombres de permisos del rol, listos para las plantillas
    public static Set<String> nombresDe(String codigoRol) {
        Set<String> nombres = new LinkedHashSet<>();
        for (Permiso p : de(codigoRol)) {
            nombres.add(p.name());
        }
        return nombres;
    }

    // tabla completa rol -> permisos, para la pantalla de colaboradores
    public static Map<String, Set<String>> mapaPorRol() {
        Map<String, Set<String>> mapa = new LinkedHashMap<>();
        for (String codigo : POR_ROL.keySet()) {
            mapa.put(codigo, nombresDe(codigo));
        }
        return Collections.unmodifiableMap(mapa);
    }

    // códigos de los roles que tienen el permiso
    public static String[] roles(Permiso permiso) {
        return POR_ROL.entrySet().stream()
                .filter(e -> e.getValue().contains(permiso))
                .map(Map.Entry::getKey)
                .toArray(String[]::new);
    }

    // los servicios del Salón los ven solo quienes administran: el barista ve únicamente el menú del Café
    public static String[] rolesServicios() {
        return new String[] {ADMIN, SUPERVISOR};
    }

    // los pedidos y reservas del Café no les sirven a las estilistas, que solo ven su agenda
    public static String[] rolesPedidos() {
        return new String[] {ADMIN, SUPERVISOR, BARISTA, RECEPCIONISTA};
    }

    // el producto que recomienda cada barista lo eligen administración y supervisión
    public static String[] rolesRecomendaciones() {
        return new String[] {ADMIN, SUPERVISOR};
    }

    // true si quien inició sesión tiene alguno de los roles (códigos sin el prefijo ROLE_)
    public static boolean tieneAlgunRol(Authentication autenticacion, String... codigos) {
        if (autenticacion == null) {
            return false;
        }
        for (GrantedAuthority a : autenticacion.getAuthorities()) {
            for (String codigo : codigos) {
                if ((ColaboradorUserDetailsService.PREFIJO_ROL + codigo).equals(a.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean puedeVerServicios(String codigoRol) {
        return ADMIN.equals(codigoRol) || SUPERVISOR.equals(codigoRol);
    }

    public static boolean puedeVerPedidos(String codigoRol) {
        return !ESTILISTA.equals(codigoRol) && de(codigoRol).contains(Permiso.AGENDA);
    }

    // pantalla a la que entra cada rol al iniciar sesión
    public static String inicio(String codigoRol) {
        if (BARISTA.equals(codigoRol)) {
            return "/portal/pedidos";
        }
        if (ESTILISTA.equals(codigoRol)) {
            return "/portal/agenda";
        }
        return "/portal/resumen";
    }
}
