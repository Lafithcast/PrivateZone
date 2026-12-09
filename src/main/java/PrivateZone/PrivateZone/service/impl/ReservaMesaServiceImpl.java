/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.ReservaMesa;
import PrivateZone.PrivateZone.repository.ReservaMesaRepository;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.HorarioCafe;
import PrivateZone.PrivateZone.service.ReservaMesaService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 *
 * @author mafer
 */
@Service
public class ReservaMesaServiceImpl implements ReservaMesaService {

    static final int MAX_PERSONAS = 10;
    static final int MAX_NOMBRE = 80;

    private final ReservaMesaRepository reservaMesaRepository;
    private final Clock reloj;

    @Autowired
    public ReservaMesaServiceImpl(ReservaMesaRepository reservaMesaRepository) {
        this(reservaMesaRepository, Clock.systemDefaultZone());
    }

    // las pruebas fijan "ahora" con un reloj propio
    ReservaMesaServiceImpl(ReservaMesaRepository reservaMesaRepository, Clock reloj) {
        this.reservaMesaRepository = reservaMesaRepository;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public void guardar(ReservaMesa reserva) {
        List<String> errores = new ArrayList<>();

        String nombre = reserva.getNombre() == null ? "" : reserva.getNombre().trim();
        if (nombre.isEmpty()) {
            errores.add("cafepag.reserva.error.nombre");
        } else if (nombre.length() > MAX_NOMBRE) {
            errores.add("cafepag.reserva.error.nombreLargo");
        }

        String telefono = HorarioCafe.normalizarTelefono(reserva.getTelefono());
        if (telefono == null) {
            errores.add("cafepag.reserva.error.telefono");
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate fecha = reserva.getFecha();
        if (fecha == null) {
            errores.add("cafepag.reserva.error.fecha");
        } else if (fecha.isBefore(ahora.toLocalDate())) {
            errores.add("cafepag.reserva.error.fechaPasada");
        } else if (!HorarioCafe.esDiaAbierto(fecha)) {
            errores.add("cafepag.reserva.error.domingo");
        }

        if (reserva.getHora() == null) {
            errores.add("cafepag.reserva.error.hora");
        } else if (!HorarioCafe.dentroDelHorario(reserva.getHora())) {
            errores.add("cafepag.reserva.error.horario");
        } else if (fecha != null && fecha.equals(ahora.toLocalDate()) && !reserva.getHora().isAfter(ahora.toLocalTime())) {
            errores.add("cafepag.reserva.error.horaPasada");
        }

        Integer personas = reserva.getPersonas();
        if (personas == null || personas < 1 || personas > MAX_PERSONAS) {
            errores.add("cafepag.reserva.error.personas");
        }

        if (!errores.isEmpty()) {
            throw new CafeException(errores);
        }

        // el formulario es público: id y estado nunca se toman de lo que envía el navegador
        reserva.setId(null);
        reserva.setEstado("PENDIENTE");
        reserva.setNombre(nombre);
        reserva.setTelefono(telefono);
        reservaMesaRepository.save(reserva);
    }
}
