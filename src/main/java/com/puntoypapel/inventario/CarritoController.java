package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CarritoController {
    private final ProductoRepository productos;
    private final CobroRepository cobros;
    private final AlmacenVentas ventas;

    public CarritoController(ProductoRepository productos, CobroRepository cobros, AlmacenVentas ventas) {
        this.productos = productos;
        this.cobros = cobros;
        this.ventas = ventas;
    }

    @PostMapping("/api/ventas/carrito")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Cobro cobrar(@RequestBody CarritoRequest solicitud) {
        Map<Producto, Integer> lineas = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var articulo : solicitud.cantidades().entrySet()) {
            Producto producto = productos.bloquearPorId(articulo.getKey())
                    .orElseThrow(() -> new IllegalArgumentException("Un producto ya no está disponible."));
            int cantidad = articulo.getValue();
            if (cantidad > producto.getExistencias()) {
                throw new IllegalArgumentException("Existencias insuficientes para " + producto.getNombre() + ".");
            }
            BigDecimal precio = BigDecimal.valueOf(producto.getPrecio()).setScale(2, RoundingMode.HALF_UP);
            if (precio.signum() <= 0) {
                throw new IllegalArgumentException("Revisa el precio de " + producto.getNombre() + ".");
            }
            total = total.add(precio.multiply(BigDecimal.valueOf(cantidad)));
            lineas.put(producto, cantidad);
        }
        if (solicitud.totalEsperado() != null && total.compareTo(solicitud.totalEsperado()) != 0) {
            throw new IllegalArgumentException("El total cambió. Revisa los precios antes de cobrar.");
        }
        if (solicitud.recibido().compareTo(total) < 0) {
            throw new IllegalArgumentException("El pago no cubre el total.");
        }
        Cobro cobro = cobros.save(new Cobro(total, solicitud.recibido()));
        lineas.forEach((producto, cantidad) -> {
            producto.vender(cantidad);
            ventas.save(new Venta(cobro, producto, cantidad));
        });
        return cobro;
    }
}
