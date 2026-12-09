package PrivateZone.PrivateZone.dto;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

// datos de la pantalla "Pedidos y reservas" del portal para un día
@Data
public class PedidosDia {

    private LocalDate fecha;
    private LocalDate fechaAnterior;
    private LocalDate fechaSiguiente;
    private boolean hoy;

    private List<Pedido> pedidos = new ArrayList<>();
    private List<ReservaMesa> reservas = new ArrayList<>();

    // conteos del día
    private int pedidosPendientes;
    private int reservasPendientes;
    private int pedidosCompletados;

    // suma de los pedidos completados (lo que ya se vendió)
    private int ventasCompletadas;

    // personas esperadas en mesa: reservas que no se cancelaron
    private int personasEsperadas;
}
