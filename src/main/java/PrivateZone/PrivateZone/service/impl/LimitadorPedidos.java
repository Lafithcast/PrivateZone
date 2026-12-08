package PrivateZone.PrivateZone.service.impl;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;
import org.springframework.stereotype.Component;

// límite global simple en memoria: como máximo N pedidos al modelo por ventana, para no agotar la cuota gratuita
@Component
public class LimitadorPedidos {

    private static final int MAXIMO = 10;
    private static final long VENTANA_MILIS = 60_000;

    private final int maximo;
    private final long ventanaMilis;
    private final LongSupplier reloj;
    private final Deque<Long> instantes = new ArrayDeque<>();

    public LimitadorPedidos() {
        this(MAXIMO, VENTANA_MILIS, System::currentTimeMillis);
    }

    // para las pruebas
    LimitadorPedidos(int maximo, long ventanaMilis, LongSupplier reloj) {
        this.maximo = maximo;
        this.ventanaMilis = ventanaMilis;
        this.reloj = reloj;
    }

    // registra el pedido y devuelve true si cabe en la ventana; si no cabe no se registra
    public synchronized boolean permitir() {
        long ahora = reloj.getAsLong();
        while (!instantes.isEmpty() && ahora - instantes.peekFirst() >= ventanaMilis) {
            instantes.pollFirst();
        }
        if (instantes.size() >= maximo) {
            return false;
        }
        instantes.addLast(ahora);
        return true;
    }
}
