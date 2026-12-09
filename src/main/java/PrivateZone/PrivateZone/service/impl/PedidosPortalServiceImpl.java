package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.dto.PedidosDia;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.PedidosPortalService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidosPortalServiceImpl implements PedidosPortalService {

    private final PedidoRepository pedidoRepository;
    private final ReservaMesaRepository reservaMesaRepository;
    private final Clock reloj;

    @Autowired
    public PedidosPortalServiceImpl(PedidoRepository pedidoRepository, ReservaMesaRepository reservaMesaRepository) {
        this(pedidoRepository, reservaMesaRepository, Clock.systemDefaultZone());
    }

    // para las pruebas: permite fijar "hoy"
    PedidosPortalServiceImpl(PedidoRepository pedidoRepository, ReservaMesaRepository reservaMesaRepository, Clock reloj) {
        this.pedidoRepository = pedidoRepository;
        this.reservaMesaRepository = reservaMesaRepository;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public PedidosDia getDia(LocalDate fecha) {
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate dia = fecha != null ? fecha : hoy;

        PedidosDia d = new PedidosDia();
        d.setFecha(dia);
        d.setFechaAnterior(dia.minusDays(1));
        d.setFechaSiguiente(dia.plusDays(1));
        d.setHoy(dia.equals(hoy));
        d.setPedidos(pedidoRepository.findByFechaOrderByHoraRetiroAscIdAsc(dia));
        d.setReservas(reservaMesaRepository.findByFechaOrderByHoraAsc(dia));

        for (Pedido p : d.getPedidos()) {
            if (PENDIENTE.equals(p.getEstado())) {
                d.setPedidosPendientes(d.getPedidosPendientes() + 1);
            } else if (COMPLETADA.equals(p.getEstado())) {
                d.setPedidosCompletados(d.getPedidosCompletados() + 1);
                d.setVentasCompletadas(d.getVentasCompletadas() + (p.getTotal() == null ? 0 : p.getTotal()));
            }
        }
        for (ReservaMesa r : d.getReservas()) {
            if (PENDIENTE.equals(r.getEstado())) {
                d.setReservasPendientes(d.getReservasPendientes() + 1);
            }
            if (!CANCELADA.equals(r.getEstado()) && r.getPersonas() != null) {
                d.setPersonasEsperadas(d.getPersonasEsperadas() + r.getPersonas());
            }
        }
        return d;
    }

    @Override
    @Transactional
    public void cambiarEstadoPedido(Long id, String estado) {
        Pedido pedido = (id == null ? null : pedidoRepository.findById(id).orElse(null));
        if (pedido == null) {
            throw new CafeException(List.of("pedidosPortal.error.pedidoNoExiste"));
        }
        validarTransicion(pedido.getEstado(), estado);
        pedido.setEstado(estado);
        pedidoRepository.save(pedido);
    }

    @Override
    @Transactional
    public void cambiarEstadoReserva(Long id, String estado) {
        ReservaMesa reserva = (id == null ? null : reservaMesaRepository.findById(id).orElse(null));
        if (reserva == null) {
            throw new CafeException(List.of("pedidosPortal.error.reservaNoExiste"));
        }
        validarTransicion(reserva.getEstado(), estado);
        reserva.setEstado(estado);
        reservaMesaRepository.save(reserva);
    }

    private static void validarTransicion(String actual, String nuevo) {
        if (nuevo == null || !TRANSICIONES.getOrDefault(actual, List.of()).contains(nuevo)) {
            throw new CafeException(List.of("pedidosPortal.error.transicion"));
        }
    }
}
