package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompraTest {
    @Test
    void conservaElCostoHistoricoYCalculaPerdidas() {
        Producto producto = new Producto("Goma", 5, 2);
        producto.establecerCostoInicial(BigDecimal.valueOf(3));
        producto.recibirCompra(6, BigDecimal.valueOf(7));
        Venta venta = new Venta(producto, 2);
        producto.vender(2);
        producto.recibirCompra(6, BigDecimal.valueOf(2));
        assertEquals(4, producto.costoPromedio().doubleValue());
        assertEquals(6, venta.costoUnitario().doubleValue());
        var anterior = new Venta("Sin costo", 30, 3);
        var dia = PanelController.calcular(LocalDate.now(PanelController.ZONA),
                List.of(venta, anterior), List.of()).dias().getLast();
        assertEquals(-2, dia.utilidadBruta().doubleValue());
        assertEquals(3, dia.unidadesSinCosto());
    }

    @Test
    void rechazaDatosInvalidosSinAlterarInventario() {
        Producto producto = new Producto("Libro", 100, 1);
        assertThrows(IllegalArgumentException.class, () -> producto.recibirCompra(2, BigDecimal.TEN));
        producto.establecerCostoInicial(BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class, () -> producto.establecerCostoInicial(BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> producto.recibirCompra(2, new BigDecimal("1.001")));
        assertThrows(IllegalArgumentException.class, () -> producto.recibirCompra(Integer.MAX_VALUE, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> producto.recibirCompra(0, BigDecimal.ONE));
        assertEquals(1, producto.getExistencias());
        assertEquals(BigDecimal.TEN, producto.costoPromedio());
    }

    @Test
    void reiniciaPromedioAlReponerUnAgotado() {
        Producto producto = new Producto("Pluma", 20, 0);
        producto.recibirCompra(2, BigDecimal.TEN);
        producto.vender(2);
        producto.recibirCompra(3, BigDecimal.ONE);
        assertEquals(1, producto.costoPromedio().doubleValue());
        producto.actualizar("Pluma", 20, 4);
        assertNull(producto.costoPromedio());
    }
}
