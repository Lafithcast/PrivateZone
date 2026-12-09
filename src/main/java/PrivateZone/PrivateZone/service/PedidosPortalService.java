package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.dto.PedidosDia;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// pantalla del portal con los pedidos para llevar y las reservas de mesa del Café
public interface PedidosPortalService {

    String PENDIENTE = "PENDIENTE";
    String CONFIRMADA = "CONFIRMADA";
    String COMPLETADA = "COMPLETADA";
    String CANCELADA = "CANCELADA";

    // pendiente -> confirmada -> completada; se puede cancelar mientras no esté completada.
    // COMPLETADA y CANCELADA son finales. Aplica igual a pedidos y a reservas.
    Map<String, List<String>> TRANSICIONES = Map.of(
            PENDIENTE, List.of(CONFIRMADA, CANCELADA),
            CONFIRMADA, List.of(COMPLETADA, CANCELADA));

    // fecha null = hoy
    PedidosDia getDia(LocalDate fecha);

    void cambiarEstadoPedido(Long id, String estado);

    void cambiarEstadoReserva(Long id, String estado);
}
