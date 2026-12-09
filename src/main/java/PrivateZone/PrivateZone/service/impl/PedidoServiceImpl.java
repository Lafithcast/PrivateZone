package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.dto.PedidoForm;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.HorarioCafe;
import PrivateZone.PrivateZone.service.PedidoService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoServiceImpl implements PedidoService {

    static final int MINUTOS_PREPARACION = 15;
    static final int MAX_NOMBRE = 80;
    private static final int REDONDEO_MINUTOS = 5;
    private static final Set<String> METODOS_PAGO = Set.of(Pedido.PAGO_CAJA, Pedido.PAGO_SINPE);

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final Clock reloj;

    @Autowired
    public PedidoServiceImpl(PedidoRepository pedidoRepository, ProductoRepository productoRepository) {
        this(pedidoRepository, productoRepository, Clock.systemDefaultZone());
    }

    // las pruebas fijan "ahora" con un reloj propio
    PedidoServiceImpl(PedidoRepository pedidoRepository, ProductoRepository productoRepository, Clock reloj) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Producto> getProductosParaLlevar() {
        return productoRepository.findByDisponibleTrueAndParaLlevarTrueOrderByNombreAsc();
    }

    @Override
    public LocalTime getHoraMinimaRetiro() {
        LocalDateTime minimo = minimoRetiro(LocalDateTime.now(reloj));
        // se redondea hacia arriba a múltiplos de 5 minutos para sugerir una hora "limpia"
        int sobra = minimo.getMinute() % REDONDEO_MINUTOS;
        if (sobra != 0) {
            minimo = minimo.plusMinutes(REDONDEO_MINUTOS - sobra);
        }
        LocalTime hora = minimo.toLocalTime();
        return hora.isBefore(HorarioCafe.APERTURA) ? HorarioCafe.APERTURA : hora;
    }

    @Override
    public boolean recibePedidosHoy() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDateTime minimo = minimoRetiro(ahora);
        return HorarioCafe.esDiaAbierto(ahora.toLocalDate())
                && minimo.toLocalDate().equals(ahora.toLocalDate())
                && minimo.toLocalTime().isBefore(HorarioCafe.CIERRE);
    }

    @Override
    @Transactional
    public Pedido crear(PedidoForm form) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        List<String> errores = new ArrayList<>();

        // ---------- carrito ----------
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        boolean cantidadInvalida = false;
        if (form.getCantidades() != null) {
            for (Map.Entry<Long, Integer> e : form.getCantidades().entrySet()) {
                Integer cantidad = e.getValue();
                if (e.getKey() == null || cantidad == null || cantidad == 0) {
                    continue;
                }
                if (cantidad < 0 || cantidad > MAX_POR_PRODUCTO) {
                    cantidadInvalida = true;
                } else {
                    cantidades.put(e.getKey(), cantidad);
                }
            }
        }
        if (cantidadInvalida) {
            errores.add("pedido.error.cantidad");
        }
        Map<Long, Producto> productos = new LinkedHashMap<>();
        if (cantidades.isEmpty() && !cantidadInvalida) {
            errores.add("pedido.error.vacio");
        } else if (!cantidades.isEmpty()) {
            for (Producto p : productoRepository.findAllById(cantidades.keySet())) {
                productos.put(p.getId(), p);
            }
            boolean noDisponible = false;
            for (Long id : cantidades.keySet()) {
                Producto p = productos.get(id);
                if (p == null || !p.isDisponible() || !p.isParaLlevar()) {
                    noDisponible = true;
                }
            }
            if (noDisponible) {
                errores.add("pedido.error.noDisponible");
            }
        }

        // ---------- cliente ----------
        String nombre = form.getNombre() == null ? "" : form.getNombre().trim();
        if (nombre.isEmpty()) {
            errores.add("pedido.error.nombre");
        } else if (nombre.length() > MAX_NOMBRE) {
            errores.add("pedido.error.nombreLargo");
        }
        String telefono = HorarioCafe.normalizarTelefono(form.getTelefono());
        if (telefono == null) {
            errores.add("pedido.error.telefono");
        }

        // ---------- retiro y pago ----------
        LocalTime hora = form.getHoraRetiro();
        if (!HorarioCafe.esDiaAbierto(ahora.toLocalDate())) {
            errores.add("pedido.error.cerradoHoy");
        } else if (hora == null) {
            errores.add("pedido.error.hora");
        } else if (!HorarioCafe.dentroDelHorario(hora)) {
            errores.add("pedido.error.horario");
        } else if (hora.isBefore(minimoRetiro(ahora).toLocalTime().truncatedTo(ChronoUnit.MINUTES))
                || !minimoRetiro(ahora).toLocalDate().equals(ahora.toLocalDate())) {
            errores.add("pedido.error.horaMinima");
        }
        if (form.getMetodoPago() == null || !METODOS_PAGO.contains(form.getMetodoPago())) {
            errores.add("pedido.error.pago");
        }

        if (!errores.isEmpty()) {
            throw new CafeException(errores);
        }

        Pedido pedido = new Pedido();
        pedido.setNombre(nombre);
        pedido.setTelefono(telefono);
        pedido.setFecha(ahora.toLocalDate());
        pedido.setHoraRetiro(hora.truncatedTo(ChronoUnit.MINUTES));
        pedido.setMetodoPago(form.getMetodoPago());
        pedido.setEstado("PENDIENTE");
        pedido.setCreadoEn(ahora.truncatedTo(ChronoUnit.SECONDS));
        int total = 0;
        for (Map.Entry<Long, Integer> e : cantidades.entrySet()) {
            Producto p = productos.get(e.getKey());
            pedido.agregarDetalle(p, e.getValue());
            total += p.getPrecio() * e.getValue();
        }
        pedido.setTotal(total);
        return pedidoRepository.save(pedido);
    }

    private static LocalDateTime minimoRetiro(LocalDateTime ahora) {
        return ahora.plusMinutes(MINUTOS_PREPARACION);
    }
}
