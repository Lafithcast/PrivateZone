package PrivateZone.PrivateZone.dto;

import PrivateZone.PrivateZone.domain.Colaborador;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

// datos de la pantalla "Agenda de citas" del portal, ya calculados para mostrarse
@Data
public class AgendaDia {

    private LocalDate fecha;
    private LocalDate fechaAnterior;
    private LocalDate fechaSiguiente;
    private boolean hoy;
    private String fechaTexto;

    // filtros aplicados (null = sin filtro)
    private String estadoFiltro;
    private Long especialistaFiltro;

    // true cuando el usuario es ESTILISTA y solo ve sus citas (no se muestra el filtro de especialista)
    private boolean soloPropias;

    // conteos del día completo, sin tener en cuenta los filtros
    private int total;
    private int pendientes;
    private int confirmadas;
    private int enCurso;
    private int completadas;
    private int canceladas;

    // especialistas del Salón para el filtro
    private List<Colaborador> especialistas = new ArrayList<>();

    private List<FilaAgenda> citas = new ArrayList<>();

    // una fila de la tabla: una cita del Salón
    @Data
    public static class FilaAgenda {

        private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

        private Long id;
        private LocalTime hora;
        private String cliente;
        private String telefono;
        private String servicio;
        private int duracionMinutos;

        // null cuando la cita no tiene especialista asignada
        private String especialista;

        private String estado;
        private String estadoClase;

        // estados a los que se puede pasar desde el actual
        private List<String> acciones = new ArrayList<>();

        public String getHoraTexto() {
            return hora.format(FORMATO_HORA);
        }
    }
}
