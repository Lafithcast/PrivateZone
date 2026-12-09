package PrivateZone.PrivateZone.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.regex.Pattern;

/**
 * Reglas fijas del Café que comparten las reservas de mesa y los pedidos para llevar:
 * mismo horario que el Salón (lunes a sábado de 8:00 a 17:00) y teléfono de Costa Rica.
 */
public final class HorarioCafe {

    public static final LocalTime APERTURA = LocalTime.of(8, 0);
    public static final LocalTime CIERRE = LocalTime.of(17, 0);
    public static final DayOfWeek DIA_CERRADO = DayOfWeek.SUNDAY;

    // 8 dígitos, con espacios o guiones opcionales y el prefijo +506 opcional
    private static final Pattern TELEFONO_CR = Pattern.compile("(?:\\+?506)?[0-9]{8}");

    private HorarioCafe() {
    }

    public static boolean esDiaAbierto(LocalDate fecha) {
        return fecha.getDayOfWeek() != DIA_CERRADO;
    }

    // el Café atiende desde la apertura hasta antes del cierre
    public static boolean dentroDelHorario(LocalTime hora) {
        return !hora.isBefore(APERTURA) && hora.isBefore(CIERRE);
    }

    /** Devuelve el teléfono como "8888-8888", o null si no es un teléfono válido de Costa Rica. */
    public static String normalizarTelefono(String telefono) {
        if (telefono == null) {
            return null;
        }
        String limpio = telefono.replaceAll("[\\s\\-]", "");
        if (!TELEFONO_CR.matcher(limpio).matches()) {
            return null;
        }
        String ocho = limpio.substring(limpio.length() - 8);
        return ocho.substring(0, 4) + "-" + ocho.substring(4);
    }
}
