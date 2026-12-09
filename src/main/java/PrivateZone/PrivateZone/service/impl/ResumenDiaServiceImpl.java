/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package PrivateZone.PrivateZone.service.impl;

/**
 *
 * @author home
 */

import PrivateZone.PrivateZone.domain.Cita;
import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.dto.ResumenDia;
import PrivateZone.PrivateZone.repository.CitaRepository;
import PrivateZone.PrivateZone.repository.PedidoRepository;
import PrivateZone.PrivateZone.repository.PromocionRepository;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import PrivateZone.PrivateZone.service.ResumenDiaService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResumenDiaServiceImpl implements ResumenDiaService {

    // estados que reconoce el resumen; cualquier otro se muestra tal cual y cuenta como pendiente
    private static final String PENDIENTE = "PENDIENTE";
    private static final String CONFIRMADA = "CONFIRMADA";
    private static final String EN_CURSO = "EN_CURSO";
    private static final String COMPLETADA = "COMPLETADA";
    private static final String CANCELADA = "CANCELADA";
    static final List<String> ESTADOS = List.of(PENDIENTE, CONFIRMADA, EN_CURSO, COMPLETADA, CANCELADA);

    private static final String AREA_SALON = "SALON";
    private static final String AREA_CAFE = "CAFE";

    private static final int DIAS_VENCE_PRONTO = 7;

    private final CitaRepository citaRepository;
    private final ReservaMesaRepository reservaMesaRepository;
    private final PromocionRepository promocionRepository;
    private final PedidoRepository pedidoRepository;

    public ResumenDiaServiceImpl(CitaRepository citaRepository, ReservaMesaRepository reservaMesaRepository,
            PromocionRepository promocionRepository, PedidoRepository pedidoRepository) {
        this.citaRepository = citaRepository;
        this.reservaMesaRepository = reservaMesaRepository;
        this.promocionRepository = promocionRepository;
        this.pedidoRepository = pedidoRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenDia getResumen(LocalDate fecha) {
        List<Cita> citas = citaRepository.findByFechaOrderByHoraAsc(fecha);
        List<ReservaMesa> mesas = reservaMesaRepository.findByFechaOrderByHoraAsc(fecha);
        List<Pedido> pedidos = pedidoRepository.findByFechaOrderByHoraRetiroAscIdAsc(fecha);

        ResumenDia resumen = new ResumenDia();
        resumen.setFecha(fecha);
        int horas = ResumenDia.HORA_FIN - ResumenDia.HORA_INICIO;
        long[] porHoraSalon = new long[horas];
        long[] porHoraCafe = new long[horas];

        int completadas = 0;
        int canceladas = 0;
        long ventasSalon = 0;
        int citasCompletadasSalon = 0;
        for (Cita c : citas) {
            String estado = normalizar(c.getEstado());
            if (COMPLETADA.equals(estado)) {
                completadas++;
                citasCompletadasSalon++;
                ventasSalon += c.getServicio().getPrecio();
                sumarEnHora(porHoraSalon, c.getHora(), c.getServicio().getPrecio());
            } else if (CANCELADA.equals(estado)) {
                canceladas++;
            }
            ResumenDia.FilaCita f = fila(c.getHora(), c.getNombre(), AREA_SALON, c.getEstado());
            f.setServicio(c.getServicio().getNombre());
            f.setEspecialista(c.getEspecialista() != null ? c.getEspecialista().getNombre() : null);
            resumen.getCitas().add(f);
        }
        for (ReservaMesa m : mesas) {
            String estado = normalizar(m.getEstado());
            if (COMPLETADA.equals(estado)) {
                completadas++;
            } else if (CANCELADA.equals(estado)) {
                canceladas++;
            }
            ResumenDia.FilaCita f = fila(m.getHora(), m.getNombre(), AREA_CAFE, m.getEstado());
            f.setPersonas(m.getPersonas());
            resumen.getCitas().add(f);
        }
        resumen.getCitas().sort(Comparator.comparing(ResumenDia.FilaCita::getHora));

        int total = citas.size() + mesas.size();
        resumen.setTotalCitas(total);
        resumen.setCompletadas(completadas);
        resumen.setCanceladas(canceladas);
        resumen.setPendientes(total - completadas - canceladas);

        // ventas del Café: pedidos para llevar completados, ubicados en la hora de retiro
        long ventasCafe = 0;
        int pedidosCompletados = 0;
        for (Pedido p : pedidos) {
            if (COMPLETADA.equals(normalizar(p.getEstado())) && p.getTotal() != null) {
                pedidosCompletados++;
                ventasCafe += p.getTotal();
                sumarEnHora(porHoraCafe, p.getHoraRetiro(), p.getTotal());
            }
        }
        resumen.setVentasSalon(ventasSalon);
        resumen.setCitasCompletadasSalon(citasCompletadasSalon);
        resumen.setVentasCafe(ventasCafe);
        resumen.setPedidosCompletados(pedidosCompletados);
        for (int h = 0; h < horas; h++) {
            resumen.getVentasPorHoraSalon().add(porHoraSalon[h]);
            resumen.getVentasPorHoraCafe().add(porHoraCafe[h]);
        }

        // clientes atendidos = clientes distintos (por teléfono) con cita, reserva o pedido completado
        int atendidos = clientesAtendidos(citas, mesas, pedidos);
        resumen.setClientesAtendidos(atendidos);
        LocalDate mismoDiaAnterior = fecha.minusWeeks(1);
        int anteriores = clientesAtendidos(citaRepository.findByFechaOrderByHoraAsc(mismoDiaAnterior),
                reservaMesaRepository.findByFechaOrderByHoraAsc(mismoDiaAnterior),
                pedidoRepository.findByFechaOrderByHoraRetiroAscIdAsc(mismoDiaAnterior));
        if (anteriores > 0) {
            resumen.setVariacionClientes((int) Math.round((atendidos - anteriores) * 100.0 / anteriores));
        }

        // promociones: vigentes hoy, programadas (activas que aún no empiezan) y las que vencen en la semana
        int vigentes = 0;
        int programadas = 0;
        int vencenPronto = 0;
        for (Promocion p : promocionRepository.findByActivaTrueOrderByOrdenAsc()) {
            if (p.getFechaInicio() != null && p.getFechaInicio().isAfter(fecha)) {
                programadas++;
            } else if (p.getFechaFin() == null || !p.getFechaFin().isBefore(fecha)) {
                vigentes++;
                if (p.getFechaFin() != null && !p.getFechaFin().isAfter(fecha.plusDays(DIAS_VENCE_PRONTO))) {
                    vencenPronto++;
                }
            }
        }
        resumen.setPromocionesActivas(vigentes);
        resumen.setPromocionesProgramadas(programadas);
        resumen.setPromocionesVencenPronto(vencenPronto);
        return resumen;
    }

    private int clientesAtendidos(List<Cita> citas, List<ReservaMesa> mesas, List<Pedido> pedidos) {
        Set<String> telefonos = new HashSet<>();
        for (Cita c : citas) {
            if (COMPLETADA.equals(normalizar(c.getEstado()))) {
                telefonos.add(soloDigitos(c.getTelefono()));
            }
        }
        for (ReservaMesa m : mesas) {
            if (COMPLETADA.equals(normalizar(m.getEstado()))) {
                telefonos.add(soloDigitos(m.getTelefono()));
            }
        }
        for (Pedido p : pedidos) {
            if (COMPLETADA.equals(normalizar(p.getEstado()))) {
                telefonos.add(soloDigitos(p.getTelefono()));
            }
        }
        return telefonos.size();
    }

    private static String soloDigitos(String telefono) {
        return telefono == null ? "" : telefono.replaceAll("\\D", "");
    }

    // suma el monto en la barra de su hora; lo que cae fuera del horario no se grafica
    private static void sumarEnHora(long[] porHora, LocalTime hora, long monto) {
        if (hora == null) {
            return;
        }
        int indice = hora.getHour() - ResumenDia.HORA_INICIO;
        if (indice >= 0 && indice < porHora.length) {
            porHora[indice] += monto;
        }
    }

    private ResumenDia.FilaCita fila(LocalTime hora, String cliente, String area, String estadoBd) {
        ResumenDia.FilaCita f = new ResumenDia.FilaCita();
        f.setHora(hora);
        f.setCliente(cliente);
        f.setArea(area);
        String estado = normalizar(estadoBd);
        // un estado desconocido se muestra tal cual
        f.setEstado(ESTADOS.contains(estado) ? estado : estadoBd);
        f.setEstadoClase(switch (estado) {
            case PENDIENTE -> "pz-res-pendiente";
            case CONFIRMADA -> "pz-res-confirmada";
            case EN_CURSO -> "pz-res-curso";
            case COMPLETADA -> "pz-res-completada";
            case CANCELADA -> "pz-res-cancelada";
            default -> "pz-res-otro";
        });
        return f;
    }

    private static String normalizar(String estado) {
        return estado == null ? "" : estado.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    }
}
