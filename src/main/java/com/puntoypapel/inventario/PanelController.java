package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PanelController {
    static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private final VentaRepository ventas;
    private final ProductoRepository productos;

    public PanelController(VentaRepository ventas, ProductoRepository productos) {
        this.ventas = ventas;
        this.productos = productos;
    }

    public record Dia(LocalDate fecha, BigDecimal ingresos, long operaciones, long unidades,
                      BigDecimal utilidadBruta, long unidadesSinCosto) {}
    public record Destacado(UUID id, String nombre, long unidades) {}
    public record Alerta(UUID id, String nombre, int existencias, int minimo) {}
    public record Panel(List<Dia> dias, List<Destacado> destacados, List<Alerta> alertas) {}

    @GetMapping("/api/panel")
    @Transactional(readOnly = true)
    public ResponseEntity<Panel> consultar() {
        LocalDate hoy = LocalDate.now(ZONA);
        var lineas = ventas.findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
                hoy.minusDays(6).atStartOfDay(ZONA).toInstant(),
                hoy.plusDays(1).atStartOfDay(ZONA).toInstant());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(calcular(hoy, lineas, productos.stockBajo()));
    }

    static Panel calcular(LocalDate hoy, List<Venta> lineas, List<Producto> stockBajo) {
        var dias = new LinkedHashMap<LocalDate, Dia>();
        for (int i = 6; i >= 0; i--) {
            LocalDate fecha = hoy.minusDays(i);
            dias.put(fecha, new Dia(fecha, BigDecimal.ZERO, 0, 0, BigDecimal.ZERO, 0));
        }
        var ranking = new LinkedHashMap<UUID, Destacado>();
        Set<UUID> operaciones = new HashSet<>();
        for (Venta linea : lineas) {
            LocalDate fecha = linea.getFecha().atZone(ZONA).toLocalDate();
            Dia dia = dias.get(fecha);
            if (dia == null) continue;
            UUID cobro = linea.getCobroId() == null ? linea.getId() : linea.getCobroId();
            BigDecimal utilidad = dia.utilidadBruta();
            long pendientes = dia.unidadesSinCosto();
            if (linea.costoUnitario() == null) {
                pendientes += linea.getCantidad();
            } else {
                utilidad = utilidad.add(BigDecimal.valueOf(linea.getTotal()))
                        .subtract(linea.costoUnitario().multiply(BigDecimal.valueOf(linea.getCantidad())));
            }
            dias.put(fecha, new Dia(fecha, dia.ingresos().add(BigDecimal.valueOf(linea.getTotal())),
                    dia.operaciones() + (operaciones.add(cobro) ? 1 : 0), dia.unidades() + linea.getCantidad(), utilidad, pendientes));
            ranking.compute(linea.getProductoId(), (id, previo) -> previo == null
                    ? new Destacado(id, linea.getNombreProducto(), linea.getCantidad())
                    : new Destacado(id, previo.nombre(), previo.unidades() + linea.getCantidad()));
        }
        var destacados = ranking.values().stream()
                .sorted(Comparator.comparingLong(Destacado::unidades).reversed()
                        .thenComparing(Destacado::nombre).thenComparing(Destacado::id))
                .limit(5).toList();
        var alertas = stockBajo.stream().map(p -> new Alerta(p.getId(), p.getNombre(),
                p.getExistencias(), p.getStockMinimo())).toList();
        return new Panel(List.copyOf(dias.values()), destacados, alertas);
    }
}
