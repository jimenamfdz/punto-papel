package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CarritoRequestTest {
    private final UUID id = UUID.randomUUID();

    private CarritoRequest pedido(String cantidad, String pago) {
        var articulo = new CarritoRequest.Articulo(id, new BigDecimal(cantidad));
        return new CarritoRequest(List.of(articulo, articulo), new BigDecimal(pago), null);
    }

    @Test
    void agrupaRepetidosSinDesbordar() {
        assertEquals(6, pedido("3", "20").cantidades().get(id));
        assertThrows(IllegalArgumentException.class, () -> pedido("2147483647", "20").cantidades());
    }

    @Test
    void rechazaArticulosInvalidos() {
        assertThrows(IllegalArgumentException.class,
                () -> new CarritoRequest(List.of(), BigDecimal.TEN, null).cantidades());
        for (String cantidad : List.of("-1", "0", "1.5")) {
            assertThrows(IllegalArgumentException.class, () -> pedido(cantidad, "10").cantidades());
        }
    }

    @Test
    void rechazaPagosInvalidos() {
        for (String pago : List.of("0", "-1", "10.005", "100000000000000")) {
            assertThrows(IllegalArgumentException.class, () -> pedido("1", pago).cantidades());
        }
    }
}
