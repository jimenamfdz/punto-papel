package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public record CarritoRequest(List<Articulo> articulos, BigDecimal recibido, BigDecimal totalEsperado) {
    public record Articulo(UUID productoId, BigDecimal cantidad) {}

    public Map<UUID, Integer> cantidades() {
        if (articulos == null || articulos.isEmpty()) {
            throw new IllegalArgumentException("Agrega productos al carrito.");
        }
        if (recibido == null || recibido.signum() <= 0 || recibido.scale() > 2
                || recibido.precision() - recibido.scale() > 14) {
            throw new IllegalArgumentException("Ingresa un pago válido con hasta dos decimales.");
        }
        // Adquirir los bloqueos en el mismo orden para todas las cajas.
        Map<UUID, Integer> cantidades = new TreeMap<>();
        for (Articulo articulo : articulos) {
            if (articulo == null || articulo.productoId() == null || articulo.cantidad() == null
                    || articulo.cantidad().signum() <= 0 || articulo.cantidad().scale() > 0
                    || articulo.cantidad().compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
                throw new IllegalArgumentException("Cada artículo requiere un producto y una cantidad positiva.");
            }
            int anterior = cantidades.getOrDefault(articulo.productoId(), 0);
            if (articulo.cantidad().intValueExact() > Integer.MAX_VALUE - anterior) {
                throw new IllegalArgumentException("La cantidad es demasiado grande.");
            }
            cantidades.put(articulo.productoId(), anterior + articulo.cantidad().intValueExact());
        }
        return cantidades;
    }
}
