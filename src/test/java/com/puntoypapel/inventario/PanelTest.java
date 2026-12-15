package com.puntoypapel.inventario;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanelTest {
    @Test
    void completaDiasSinVentasYUsaMedianocheLocal() {
        var hoy = LocalDate.of(2026, 12, 15);
        var panel = PanelController.calcular(hoy, List.of(), List.of());
        assertEquals(hoy.minusDays(6), panel.dias().get(0).fecha());
        assertEquals(hoy, panel.dias().get(6).fecha());
        assertTrue(panel.dias().stream().allMatch(d -> d.ingresos().signum() == 0 && d.operaciones() == 0));
        assertTrue(panel.destacados().isEmpty());
        assertEquals(Instant.parse("2026-12-15T06:00:00Z"), hoy.atStartOfDay(PanelController.ZONA).toInstant());
    }

    @Test
    void agrupaPorIdYOrdenaPorUnidadesNoPorPrecio() {
        var lineas = new ArrayList<Venta>();
        UUID id = UUID.randomUUID();
        lineas.add(new Venta(id, "Lápiz", 1, 5));
        lineas.add(new Venta(id, "Lápiz", 1, 6));
        for (int i = 1; i <= 6; i++) lineas.add(new Venta(UUID.randomUUID(), "Lápiz", 99, i));
        var panel = PanelController.calcular(LocalDate.now(PanelController.ZONA), lineas, List.of());
        assertEquals(5, panel.destacados().size());
        assertEquals(id, panel.destacados().get(0).id());
        assertEquals(11, panel.destacados().get(0).unidades());
        assertEquals(6, panel.destacados().get(1).unidades());
    }
}
