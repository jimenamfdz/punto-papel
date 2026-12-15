package com.puntoypapel.inventario;

import com.lowagie.text.Document;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class TicketPdf {
    private static final float ANCHO = 80 * 72f / 25.4f;
    private static final float MARGEN = 13;
    private static final float UTIL = ANCHO - 2 * MARGEN;
    private static final int MAX_ALTO = 800;
    private static final DateTimeFormatter FECHA = DateTimeFormatter
            .ofPattern("dd/MM/yyyy   HH:mm:ss").withZone(ZoneId.of("America/Mexico_City"));
    private final BaseFont normal;
    private final BaseFont negrita;
    private final BaseFont titulo;
    private PdfContentByte lienzo;
    private float y;

    private TicketPdf() throws IOException {
        normal = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, false);
        negrita = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, false);
        titulo = BaseFont.createFont(BaseFont.TIMES_BOLD, BaseFont.WINANSI, false);
    }

    static byte[] generar(UUID id, Cobro cobro, List<Venta> ventas) {
        try {
            return new TicketPdf().dibujar(id, cobro, ventas);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private record Articulo(Venta venta, List<String> nombre) {
        int alto() { return 23 + nombre.size() * 11; }
    }

    private List<String> dividir(String nombre) {
        String resto = nombre.replaceAll("\\s+", " ").strip();
        List<String> resultado = new ArrayList<>();
        while (!resto.isEmpty()) {
            int fin = resto.length();
            while (fin > 1 && negrita.getWidthPoint(resto.substring(0, fin), 9) > UTIL) fin--;
            if (fin < resto.length()) {
                int espacio = resto.lastIndexOf(' ', fin);
                if (espacio > 0) fin = espacio;
            }
            resultado.add(resto.substring(0, fin));
            resto = resto.substring(fin).stripLeading();
        }
        return resultado;
    }

    private byte[] dibujar(UUID id, Cobro cobro, List<Venta> ventas) {
        List<List<Articulo>> paginas = new ArrayList<>();
        List<Articulo> pagina = new ArrayList<>();
        paginas.add(pagina);
        int alto = 110;
        for (int i = 0; i < ventas.size(); i++) {
            Venta venta = ventas.get(i);
            Articulo articulo = new Articulo(venta, dividir(venta.getNombreProducto()));
            int reserva = i == ventas.size() - 1 ? 110 : 24;
            if (alto + articulo.alto() + reserva > MAX_ALTO && !pagina.isEmpty()) {
                pagina = new ArrayList<>();
                paginas.add(pagina);
                alto = 110;
            }
            pagina.add(articulo);
            alto += articulo.alto();
        }
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            PdfWriter writer = PdfWriter.getInstance(doc, salida);
            for (int i = 0; i < paginas.size(); i++) {
                boolean ultima = i == paginas.size() - 1;
                int altura = 110 + paginas.get(i).stream().mapToInt(Articulo::alto).sum()
                        + (ultima ? 102 : 24);
                doc.setPageSize(new Rectangle(ANCHO, altura));
                if (i == 0) doc.open(); else doc.newPage();
                lienzo = writer.getDirectContent();
                y = altura - 21;
                centro("P A P E L E R Í A", negrita, 8);
                y -= 22;
                centro("Punto & Papel", titulo, 21);
                y -= 16;
                centro("TICKET DE VENTA   /   MXN", negrita, 8);
                y -= 15;
                par(FECHA.format(ventas.get(0).getFecha()) + "  CDMX", (i + 1) + " / " + paginas.size(), normal, 8);
                y -= 12;
                centro("Folio  " + id, normal, 7.5f);
                y -= 8;
                linea();
                y -= 13;
                for (Articulo articulo : paginas.get(i)) {
                    for (String parte : articulo.nombre()) {
                        texto(parte, MARGEN, negrita, 9);
                        y -= 11;
                    }
                    Venta v = articulo.venta();
                    par(v.getCantidad() + " x " + dinero(v.getPrecioUnitario()), dinero(v.getTotal()), normal, 9);
                    y -= 23;
                }
                if (ultima) {
                    linea();
                    y -= 20;
                    par("TOTAL", dinero(cobro == null ? ventas.get(0).getTotal() : cobro.getTotal()), negrita, 13);
                    y -= 17;
                    if (cobro != null) {
                        par("Efectivo recibido", dinero(cobro.getRecibido()), normal, 9);
                        y -= 14;
                        par("Cambio", dinero(cobro.getCambio()), negrita, 10);
                    } else {
                        centro("Pago y cambio no registrados", normal, 8);
                        y -= 14;
                    }
                    y -= 12;
                    linea();
                    y -= 18;
                    centro("¡Gracias por tu compra!", titulo, 12);
                } else {
                    centro("Continúa en la siguiente página", normal, 8);
                }
            }
        }
        return salida.toByteArray();
    }

    private static String dinero(Number valor) {
        return String.format(Locale.US, "$%,.2f", new BigDecimal(valor.toString()));
    }

    private void linea() {
        lienzo.setLineWidth(0.6f);
        lienzo.moveTo(MARGEN, y);
        lienzo.lineTo(ANCHO - MARGEN, y);
        lienzo.stroke();
    }

    private void texto(String valor, float x, BaseFont fuente, float tam) {
        lienzo.beginText();
        lienzo.setFontAndSize(fuente, tam);
        lienzo.setTextMatrix(x, y);
        lienzo.showText(valor);
        lienzo.endText();
    }

    private void centro(String valor, BaseFont fuente, float tam) {
        texto(valor, (ANCHO - fuente.getWidthPoint(valor, tam)) / 2, fuente, tam);
    }

    private void par(String izquierda, String derecha, BaseFont fuente, float tam) {
        float ancho = fuente.getWidthPoint(izquierda + derecha, tam);
        float ajustado = Math.min(tam, tam * (UTIL - 6) / ancho);
        texto(izquierda, MARGEN, fuente, ajustado);
        texto(derecha, ANCHO - MARGEN - fuente.getWidthPoint(derecha, ajustado), fuente, ajustado);
    }
}
