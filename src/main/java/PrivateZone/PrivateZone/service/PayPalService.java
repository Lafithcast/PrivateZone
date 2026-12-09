package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.config.PayPalProperties;
import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.repository.CitaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PayPalService {

    public static final String CITA_POR_PAGAR = "citaPorPagarId";

    private static final String PENDIENTE = "PENDIENTE";

    private final PayPalClient cliente;
    private final PayPalProperties propiedades;
    private final CitaRepository citaRepository;
    private final CitaService citaService;

    public PayPalService(PayPalClient cliente, PayPalProperties propiedades,
            CitaRepository citaRepository, CitaService citaService) {
        this.cliente = cliente;
        this.propiedades = propiedades;
        this.citaRepository = citaRepository;
        this.citaService = citaService;
    }

    @Transactional
    public String iniciarPago(Cita cita) {
        if (!PENDIENTE.equals(cita.getEstado()) || cita.getPaypalCaptureId() != null) {
            throw new IllegalStateException("La cita no está pendiente de pago.");
        }
        Map<String, Object> cuerpo = Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "reference_id", "CITA-" + cita.getId(),
                        "description", "Cita en Private Zone: " + cita.getServicio().getNombre(),
                        "amount", Map.of(
                                "currency_code", propiedades.moneda(),
                                "value", montoEnMoneda(cita).toPlainString()))),
                "payment_source", Map.of("paypal", Map.of("experience_context", Map.of(
                        "brand_name", "Private Zone Wellness",
                        "user_action", "PAY_NOW",
                        "shipping_preference", "NO_SHIPPING",
                        "return_url", propiedades.returnUrl(),
                        "cancel_url", propiedades.cancelUrl()))));

        Map<?, ?> orden = cliente.crearOrden(cuerpo, "CITA-" + cita.getId());
        cita.setPaypalOrderId((String) orden.get("id"));
        citaRepository.save(cita);

        for (Object enlace : (List<?>) orden.get("links")) {
            Map<?, ?> datos = (Map<?, ?>) enlace;
            String rel = (String) datos.get("rel");
            if ("payer-action".equals(rel) || "approve".equals(rel)) {
                return (String) datos.get("href");
            }
        }
        throw new IllegalStateException("PayPal no devolvió la URL de aprobación.");
    }

    @Transactional
    public Cita capturarPago(String idOrden, Long citaDeLaSesion) {
        Cita cita = citaRepository.findByPaypalOrderId(idOrden)
                .orElseThrow(() -> new NoSuchElementException("Orden desconocida."));
        if (citaDeLaSesion == null || !cita.getId().equals(citaDeLaSesion)) {
            throw new AccessDeniedException("La cita no pertenece a esta sesión.");
        }
        if (cita.getPaypalCaptureId() != null) {
            return cita;
        }
        if (!PENDIENTE.equals(cita.getEstado())) {
            throw new IllegalStateException("La cita ya no está pendiente: " + cita.getEstado());
        }

        Map<?, ?> resultado = cliente.capturarOrden(idOrden);
        if (!"COMPLETED".equals(resultado.get("status"))) {
            throw new IllegalStateException("El pago no fue completado: " + resultado.get("status"));
        }
        Map<?, ?> captura = (Map<?, ?>) ((List<?>) ((Map<?, ?>) ((Map<?, ?>) ((List<?>)
                resultado.get("purchase_units")).get(0)).get("payments")).get("captures")).get(0);
        BigDecimal pagado = new BigDecimal(((Map<?, ?>) captura.get("amount")).get("value").toString());
        if (pagado.compareTo(montoEnMoneda(cita)) != 0) {
            throw new IllegalStateException("El monto pagado no coincide con la cita.");
        }

        citaService.confirmarPago(cita, (String) captura.get("id"));
        return cita;
    }

    BigDecimal montoEnMoneda(Cita cita) {
        BigDecimal tipoCambio = propiedades.tipoCambio();
        if (tipoCambio == null || tipoCambio.signum() <= 0) {
            throw new IllegalStateException("El tipo de cambio no está configurado.");
        }
        return BigDecimal.valueOf(cita.getServicio().getPrecio()).divide(tipoCambio, 2, RoundingMode.HALF_UP);
    }
}
