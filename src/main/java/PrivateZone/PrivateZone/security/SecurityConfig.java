package PrivateZone.PrivateZone.security;

import PrivateZone.PrivateZone.security.Permisos.Permiso;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final int DIAS_RECORDARME = 14;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            ColaboradorUserDetailsService usuarios,
            @Value("${app.remember-me.key:private-zone-cambiar-esta-clave}") String claveRecordarme) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // cada ruta del portal exige el permiso correspondiente (ver Permisos)
                .requestMatchers("/portal/acceso-denegado").authenticated()
                .requestMatchers("/portal/colaboradores/**").hasAnyRole(Permisos.roles(Permiso.PERSONAL))
                .requestMatchers("/portal/promociones/**").hasAnyRole(Permisos.roles(Permiso.PROMOS))
                .requestMatchers("/portal/servicios/**").hasAnyRole(Permisos.rolesServicios())
                .requestMatchers("/portal/recomendaciones/**").hasAnyRole(Permisos.rolesRecomendaciones())
                .requestMatchers("/portal/productos/**").hasAnyRole(Permisos.roles(Permiso.MENU))
                .requestMatchers("/portal/pedidos/**").hasAnyRole(Permisos.rolesPedidos())
                .requestMatchers("/portal/agenda/**").hasAnyRole(Permisos.roles(Permiso.AGENDA))
                .requestMatchers("/portal/resumen/**").hasAnyRole(Permisos.roles(Permiso.REPORTES))
                .requestMatchers("/portal/**").authenticated()   // cualquier otra pantalla del portal: al menos iniciar sesión
                .anyRequest().permitAll())                       // el sitio público queda como estaba
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("correo")                     // el campo del formulario es el correo
                .successHandler(alIniciarSesion())
                .failureUrl("/login?error")
                .permitAll())
            .rememberMe(recordarme -> recordarme
                .key(claveRecordarme)
                .rememberMeParameter("recordarme")               // casilla "Recordarme" del login
                .tokenValiditySeconds(DIAS_RECORDARME * 24 * 60 * 60)
                .userDetailsService(usuarios))
            .exceptionHandling(e -> e.accessDeniedPage("/portal/acceso-denegado"))
            .logout(logout -> logout.logoutSuccessUrl("/"));     // POST /logout (botón del menú lateral)
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * El rol elegido en el formulario tiene que ser el rol asignado al colaborador.
     * Si no coincide se cierra la sesión recién creada y se vuelve al login.
     * Si coincide, cada rol entra a su pantalla (ver Permisos.inicio).
     */
    private AuthenticationSuccessHandler alIniciarSesion() {
        return (request, response, authentication) -> {
            String elegido = request.getParameter("rol");
            String asignado = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(a -> a.startsWith(ColaboradorUserDetailsService.PREFIJO_ROL))
                    .map(a -> a.substring(ColaboradorUserDetailsService.PREFIJO_ROL.length()))
                    .findFirst()
                    .orElse("");
            if (elegido == null || !elegido.equals(asignado)) {
                new SecurityContextLogoutHandler().logout(request, response, authentication);
                response.sendRedirect(request.getContextPath() + "/login?rolIncorrecto");
                return;
            }
            response.sendRedirect(request.getContextPath() + Permisos.inicio(asignado));
        };
    }
}
