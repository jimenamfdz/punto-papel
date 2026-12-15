package com.puntoypapel.inventario;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TicketPdfTest {
    @Test
    void muestraImportesFolioYProductos() throws Exception {
        UUID folio = UUID.randomUUID();
        var cobro = new Cobro(new BigDecimal("49.50"), new BigDecimal("100.00"));
        var ventas = List.of(new Venta("Lápiz de grafito", 4.75, 2),
                new Venta("Cuaderno profesional de cuadro pequeño con espiral", 40, 1));
        try (PdfReader pdf = new PdfReader(TicketPdf.generar(folio, cobro, ventas))) {
            assertEquals(1, pdf.getNumberOfPages());
            assertEquals(226.77, pdf.getPageSize(1).getWidth(), 0.1);
            String texto = new PdfTextExtractor(pdf).getTextFromPage(1);
            for (String dato : List.of(folio.toString(), "Lápiz", "Cuaderno", "$9.50", "$49.50", "$100.00", "$50.50")) {
                assertTrue(texto.contains(dato), texto);
            }
        }
    }

    @Test
    void ventaAnteriorSinDatosDePago() throws Exception {
        var venta = new Venta("Pluma", 12, 1);
        try (PdfReader pdf = new PdfReader(TicketPdf.generar(venta.getId(), null, List.of(venta)))) {
            String texto = new PdfTextExtractor(pdf).getTextFromPage(1);
            assertTrue(texto.contains("Pago y cambio no registrados"));
            assertTrue(texto.contains("$12.00"));
        }
    }

    @Test
    void conservaArticulosEntrePaginasYTotalAlFinal() throws Exception {
        var ventas = new ArrayList<Venta>();
        for (int i = 0; i < 36; i++) {
            ventas.add(new Venta("Clave-" + i + " " + "W".repeat(75), 10, 1));
        }
        var cobro = new Cobro(new BigDecimal("360"), new BigDecimal("400"));
        try (PdfReader pdf = new PdfReader(TicketPdf.generar(UUID.randomUUID(), cobro, ventas))) {
            assertTrue(pdf.getNumberOfPages() > 1);
            StringBuilder todo = new StringBuilder();
            for (int i = 1; i <= pdf.getNumberOfPages(); i++) {
                String pagina = new PdfTextExtractor(pdf).getTextFromPage(i);
                assertEquals(i == pdf.getNumberOfPages(), pagina.contains("TOTAL"));
                todo.append(pagina);
            }
            assertEquals(36, todo.toString().split("Clave-", -1).length - 1);
        }
    }
}
