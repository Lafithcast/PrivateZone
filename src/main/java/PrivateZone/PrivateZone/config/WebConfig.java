package PrivateZone.PrivateZone.config;

import PrivateZone.PrivateZone.security.PortalModeloInterceptor;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final PortalModeloInterceptor portalModeloInterceptor;

    public WebConfig(PortalModeloInterceptor portalModeloInterceptor) {
        this.portalModeloInterceptor = portalModeloInterceptor;
    }

    // idioma de cada visitante: español por defecto; se cambia con ?lang=es o ?lang=en y se guarda en la sesión
    // (el nombre del bean tiene que ser "localeResolver" para que Spring lo use)
    @Bean
    public LocaleResolver localeResolver() {
        SessionLocaleResolver resolver = new SessionLocaleResolver();
        resolver.setDefaultLocale(Locale.forLanguageTag("es"));
        return resolver;
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        interceptor.setIgnoreInvalidLocale(true);
        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor());
        registry.addInterceptor(portalModeloInterceptor).addPathPatterns("/portal/**");
    }

    // Pantallas de otras partes del proyecto que todavía no existen: el menú ya las enlaza y mientras tanto
    // muestran "Próximamente". Cuando exista el controlador real, este tiene prioridad y reemplaza la página.
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/portal/pedidos").setViewName("portal/proximamente");
        registry.addViewController("/portal/agenda").setViewName("portal/proximamente");
        registry.addViewController("/portal/promociones").setViewName("portal/proximamente");
    }
}
