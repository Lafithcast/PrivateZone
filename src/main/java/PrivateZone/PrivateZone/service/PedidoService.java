package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Pedido;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.dto.PedidoForm;
import java.time.LocalTime;
import java.util.List;

public interface PedidoService {

    // máximo de unidades de un mismo producto en un pedido
    int MAX_POR_PRODUCTO = 20;

    // productos que se pueden pedir para llevar: disponibles y marcados "para llevar"
    List<Producto> getProductosParaLlevar();

    // primera hora de retiro posible ahora (15 minutos de preparación, redondeada a 5 minutos)
    LocalTime getHoraMinimaRetiro();

    // false si hoy el Café ya no recibe pedidos (domingo o muy cerca del cierre)
    boolean recibePedidosHoy();

    // valida y guarda el pedido de hoy; lanza CafeException con todas las claves de error
    Pedido crear(PedidoForm form);
}
