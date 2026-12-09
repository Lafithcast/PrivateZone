package PrivateZone.PrivateZone.security;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * Agrega a todas las pantallas del portal los datos que necesita el menú lateral (HU-36):
 * nombre y rol de quien inició sesión, sus permisos, la pantalla de inicio de su rol y la sección actual.
 */
@Component
public class PortalModeloInterceptor implements HandlerInterceptor {

    private final ColaboradorRepository colaboradorRepository;

    public PortalModeloInterceptor(ColaboradorRepository colaboradorRepository) {
        this.colaboradorRepository = colaboradorRepository;
    }

    // las pantallas del portal no se guardan en la caché del navegador
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
            ModelAndView modelAndView) {
        if (modelAndView == null || modelAndView.getViewName() == null
                || modelAndView.getViewName().startsWith("redirect:")) {
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return;
        }
        Colaborador c = colaboradorRepository.findByCorreo(auth.getName()).orElse(null);
        if (c == null || c.getRol() == null) {
            return;
        }
        String codigo = c.getRol().getCodigo();
        modelAndView.addObject("usuarioNombre", c.getNombre());
        modelAndView.addObject("usuarioIniciales", c.getIniciales());
        modelAndView.addObject("usuarioRolCodigo", codigo);
        modelAndView.addObject("permisos", Permisos.nombresDe(codigo));
        modelAndView.addObject("veServicios", Permisos.puedeVerServicios(codigo));
        modelAndView.addObject("vePedidos", Permisos.puedeVerPedidos(codigo));
        modelAndView.addObject("veContenido", AccesoContenido.puedeGestionar(auth)); // galería y reseñas
        modelAndView.addObject("inicioPortal", Permisos.inicio(codigo));
        modelAndView.addObject("portalSeccion", seccion(request));
    }

    // "/portal/pedidos/algo" -> "pedidos"
    private static String seccion(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        String[] partes = ruta.split("/");
        return partes.length > 2 ? partes[2] : "";
    }
}
