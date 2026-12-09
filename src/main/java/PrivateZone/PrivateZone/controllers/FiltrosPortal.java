package PrivateZone.PrivateZone.controllers;

// conversión segura de parámetros de texto del portal: un valor inválido queda en null en vez de un 400
final class FiltrosPortal {

    private FiltrosPortal() {
    }

    static Long aLong(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer aEntero(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : Integer.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // filtro de disponibilidad: "si" = disponibles, "no" = pausados, otro = todos
    static Boolean aDisponible(String valor) {
        if ("si".equals(valor)) {
            return Boolean.TRUE;
        }
        if ("no".equals(valor)) {
            return Boolean.FALSE;
        }
        return null;
    }
}
