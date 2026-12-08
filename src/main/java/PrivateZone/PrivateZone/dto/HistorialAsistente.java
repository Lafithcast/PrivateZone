package PrivateZone.PrivateZone.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// conversación de una sesión con el asistente: solo textos (nunca la llave ni respuestas crudas del modelo) y contadores anti-abuso
@Data
public class HistorialAsistente implements Serializable {

    private static final long serialVersionUID = 1L;

    // "user" o "model"
    private List<Turno> turnos = new ArrayList<>();

    // mensajes enviados por la persona en esta sesión y citas que el asistente agendó
    private int mensajes;
    private int citas;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Turno implements Serializable {

        private static final long serialVersionUID = 1L;

        private String rol;
        private String texto;
    }
}
