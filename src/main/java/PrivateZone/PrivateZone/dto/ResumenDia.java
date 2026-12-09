package PrivateZone.PrivateZone.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

// datos de la pantalla "Resumen del día" del portal; los textos salen de messages.properties en la plantilla
@Data
public class ResumenDia {

    // primera hora de cada barra del gráfico: de 8:00 a 16:00 (el local cierra a las 17:00)
    public static final int HORA_INICIO = 8;
    public static final int HORA_FIN = 17;

    private LocalDate fecha;

    private int totalCitas;
    private int pendientes;
    private int completadas;
    private int canceladas;

    // Salón: servicios de citas completadas; Café: pedidos para llevar completados
    private long ventasSalon;
    private long ventasCafe;
    private int citasCompletadasSalon;
    private int pedidosCompletados;

    // ventas por hora (una posición por cada hora desde HORA_INICIO), para el gráfico
    private List<Long> ventasPorHoraCafe = new ArrayList<>();
    private List<Long> ventasPorHoraSalon = new ArrayList<>();

    private int promocionesActivas;
    private int promocionesProgramadas;
    private int promocionesVencenPronto;

    private int clientesAtendidos;

    // null cuando el mismo día de la semana anterior no tuvo clientes atendidos con qué comparar
    private Integer variacionClientes;

    private List<FilaCita> citas = new ArrayList<>();

    public long getVentasTotal() {
        return ventasSalon + ventasCafe;
    }

    // ticket promedio = ventas completadas ÷ cantidad completada; null si no hubo ninguna
    public Long getTicketCafe() {
        return pedidosCompletados == 0 ? null : Math.round((double) ventasCafe / pedidosCompletados);
    }

    public Long getTicketSalon() {
        return citasCompletadasSalon == 0 ? null : Math.round((double) ventasSalon / citasCompletadasSalon);
    }

    // etiquetas del eje X del gráfico: "8:00", "9:00", ...
    public List<String> getHorasGrafico() {
        List<String> horas = new ArrayList<>();
        for (int h = HORA_INICIO; h < HORA_FIN; h++) {
            horas.add(h + ":00");
        }
        return horas;
    }

    // una fila de la tabla: una cita del Salón o una reserva de mesa del Café
    @Data
    public static class FilaCita {

        private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

        private LocalTime hora;
        private String cliente;

        // nombre del servicio (Salón); null en una reserva de mesa
        private String servicio;

        // personas de la reserva de mesa (Café); null en una cita
        private Integer personas;

        // "SALON" o "CAFE"
        private String area;

        // null = sin especialista (sin preferencia o reserva de mesa)
        private String especialista;

        // código del estado (PENDIENTE, CONFIRMADA, ...) para traducirlo en la plantilla
        private String estado;
        private String estadoClase;

        public String getHoraTexto() {
            return hora.format(FORMATO_HORA);
        }
    }
}
