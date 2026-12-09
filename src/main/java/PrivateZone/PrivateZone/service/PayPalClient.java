package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.config.PayPalProperties;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class PayPalClient {

    private final PayPalProperties propiedades;
    private final RestClient http;
    private String token;
    private Instant expira = Instant.EPOCH;

    @Autowired
    public PayPalClient(PayPalProperties propiedades) {
        this(propiedades, RestClient.builder());
    }

    PayPalClient(PayPalProperties propiedades, RestClient.Builder constructor) {
        this.propiedades = propiedades;
        this.http = constructor.baseUrl(propiedades.baseUrl()).build();
    }

    public boolean estaConfigurado() {
        return propiedades.clientId() != null && !propiedades.clientId().isBlank()
                && propiedades.clientSecret() != null && !propiedades.clientSecret().isBlank();
    }

    private synchronized String obtenerToken() {
        if (Instant.now().isBefore(expira)) {
            return token;
        }
        Map<?, ?> respuesta = http.post().uri("/v1/oauth2/token")
                .headers(h -> h.setBasicAuth(propiedades.clientId(), propiedades.clientSecret()))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body("grant_type=client_credentials")
                .retrieve().body(Map.class);
        token = (String) respuesta.get("access_token");
        long segundos = ((Number) respuesta.get("expires_in")).longValue();
        expira = Instant.now().plusSeconds(segundos - 60);
        return token;
    }

    public Map<?, ?> crearOrden(Map<String, Object> cuerpo, String idSolicitud) {
        return http.post().uri("/v2/checkout/orders")
                .headers(h -> h.setBearerAuth(obtenerToken()))
                .header("PayPal-Request-Id", idSolicitud)
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve().body(Map.class);
    }

    public Map<?, ?> capturarOrden(String idOrden) {
        return http.post().uri("/v2/checkout/orders/{id}/capture", idOrden)
                .headers(h -> h.setBearerAuth(obtenerToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of())
                .retrieve().body(Map.class);
    }
}
