package PrivateZone.PrivateZone.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paypal")
public record PayPalProperties(String baseUrl, String clientId, String clientSecret,
                               String moneda, BigDecimal tipoCambio, String returnUrl, String cancelUrl) {}
