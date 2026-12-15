package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServicioVentasPersistente {
    private final Inventario inventario;
    private final AlmacenVentas ventas;

    public ServicioVentasPersistente(Inventario inventario, AlmacenVentas ventas) {
        this.inventario = inventario;
        this.ventas = ventas;
    }

    @Transactional
    public Optional<Venta> registrarVenta(UUID productoId, int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        return inventario.bloquearPorId(productoId).map(producto -> {
            producto.vender(cantidad);
            return ventas.save(new Venta(producto.getId(), producto.getNombre(), producto.getPrecio(), cantidad));
        });
    }

    @Transactional(readOnly = true)
    public List<Venta> getVentas() {
        return List.copyOf(ventas.findAllByOrderByFechaDesc());
    }

    @Transactional(readOnly = true)
    public List<Venta> buscarVentas(UUID productoId, Instant desde, Instant hasta) {
        if (desde != null && hasta != null && !desde.isBefore(hasta)) {
            throw new IllegalArgumentException("La fecha inicial debe ser anterior a la fecha final.");
        }
        if (productoId != null && desde != null && hasta != null) {
            return List.copyOf(ventas.findByProductoIdAndFechaBetweenOrderByFechaDesc(
                    productoId, desde, hasta));
        }
        if (productoId != null) {
            return List.copyOf(ventas.findByProductoIdOrderByFechaDesc(productoId));
        }
        if (desde != null && hasta != null) {
            return List.copyOf(ventas.findByFechaBetweenOrderByFechaDesc(desde, hasta));
        }
        return getVentas();
    }

    @Transactional(readOnly = true)
    public ResumenVentas resumirVentas(UUID productoId, Instant desde, Instant hasta) {
        List<Venta> filtradas = buscarVentas(productoId, desde, hasta);
        Map<UUID, ResumenAcumulado> acumulados = new LinkedHashMap<>();
        long unidades = 0;
        BigDecimal importe = BigDecimal.ZERO;
        for (Venta venta : filtradas) {
            unidades += venta.getCantidad();
            importe = importe.add(BigDecimal.valueOf(venta.getTotal()));
            acumulados.computeIfAbsent(venta.getProductoId(), id ->
                    new ResumenAcumulado(venta.getProductoId(), venta.getNombreProducto()))
                    .agregar(venta);
        }
        List<ResumenVentas.ProductoResumen> porProducto = acumulados.values().stream()
                .map(ResumenAcumulado::resultado).toList();
        long operaciones = filtradas.stream()
                .map(v -> v.getCobroId() == null ? v.getId() : v.getCobroId()).distinct().count();
        return new ResumenVentas(operaciones, unidades, importe.doubleValue(), porProducto);
    }

    private static final class ResumenAcumulado {
        private final UUID productoId;
        private final String nombreProducto;
        private long unidades;
        private long ventas;
        private BigDecimal importe = BigDecimal.ZERO;

        private ResumenAcumulado(UUID productoId, String nombreProducto) {
            this.productoId = productoId;
            this.nombreProducto = nombreProducto;
        }

        private void agregar(Venta venta) {
            unidades += venta.getCantidad();
            ventas++;
            importe = importe.add(BigDecimal.valueOf(venta.getTotal()));
        }

        private ResumenVentas.ProductoResumen resultado() {
            return new ResumenVentas.ProductoResumen(
                    productoId, nombreProducto, unidades, importe.doubleValue(), ventas);
        }
    }
}
