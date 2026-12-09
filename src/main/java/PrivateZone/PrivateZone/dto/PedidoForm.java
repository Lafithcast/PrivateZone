package PrivateZone.PrivateZone.dto;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

// formulario público del pedido para llevar: cantidades por producto (el carrito) y datos de retiro
@Data
public class PedidoForm {

    private String nombre;
    private String telefono;

    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime horaRetiro;

    // CAJA o SINPE
    private String metodoPago;

    // id del producto -> cantidad pedida (los productos con 0 no forman parte del pedido)
    private Map<Long, Integer> cantidades = new LinkedHashMap<>();
}
