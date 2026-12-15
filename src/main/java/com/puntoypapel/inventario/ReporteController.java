package com.puntoypapel.inventario;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reportes")
public class ReporteController {
    static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final VentaRepository ventas;
    private final JdbcTemplate db;

    public ReporteController(VentaRepository ventas, JdbcTemplate db) {
        this.ventas = ventas;
        this.db = db;
    }

    record CompraFila(Instant fecha, String proveedor, String producto, int cantidad,
                      BigDecimal costo, BigDecimal total) {}

    @GetMapping(value = "/exportar", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(value = "desde", required = false) LocalDate desde,
            @RequestParam(value = "hasta", required = false) LocalDate hasta,
            Authentication autenticacion) {
        if (desde == null && hasta == null) {
            hasta = LocalDate.now(ZONA);
            desde = hasta.minusDays(6);
        } else if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Indica las fechas desde y hasta.");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial debe ser anterior o igual a la fecha final.");
        }
        Instant inicio = desde.atStartOfDay(ZONA).toInstant();
        Instant fin = hasta.plusDays(1).atStartOfDay(ZONA).toInstant();
        List<Venta> filasVentas = ventas.findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(inicio, fin);
        List<CompraFila> filasCompras = db.query("""
                SELECT fecha, proveedor, producto, cantidad, costo_unitario
                FROM compras WHERE fecha >= ? AND fecha < ? ORDER BY fecha DESC, id
                """, (rs, i) -> {
                    BigDecimal costo = rs.getBigDecimal("costo_unitario");
                    int cantidad = rs.getInt("cantidad");
                    return new CompraFila(rs.getTimestamp("fecha").toInstant(), rs.getString("proveedor"),
                            rs.getString("producto"), cantidad, costo,
                            costo.multiply(BigDecimal.valueOf(cantidad)));
                }, java.sql.Timestamp.from(inicio), java.sql.Timestamp.from(fin));
        List<InventarioFila> inventario = db.query("""
                SELECT id,nombre,categoria,existencias,stock_minimo,costo_promedio,precio
                FROM productos ORDER BY lower(nombre),id
                """, (rs, i) -> new InventarioFila(rs.getObject("id", UUID.class), rs.getString("nombre"),
                        rs.getString("categoria"), rs.getInt("existencias"), rs.getInt("stock_minimo"),
                        rs.getBigDecimal("costo_promedio"), BigDecimal.valueOf(rs.getDouble("precio"))));
        try {
            byte[] archivo = construir(desde, hasta, filasVentas, filasCompras, inventario);
            String nombre = "reporte-punto-papel-" + desde + "-" + hasta + ".xlsx";
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                    .body(archivo);
        } catch (IOException error) {
            throw new IllegalStateException("No se pudo generar el reporte.", error);
        }
    }

    record InventarioFila(UUID id, String nombre, String categoria, int existencias, int minimo,
                          BigDecimal costo, BigDecimal precio) {}

    private byte[] construir(LocalDate desde, LocalDate hasta, List<Venta> filasVentas,
                             List<CompraFila> filasCompras, List<InventarioFila> inventario) throws IOException {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            CellStyle titulo = estilo(libro, "1F5D46", true, 12);
            CellStyle encabezado = estilo(libro, "E8DED1", true, 10);
            CellStyle dinero = estilo(libro, null, false, 10);
            dinero.setDataFormat(libro.createDataFormat().getFormat("$#,##0.00"));
            CellStyle fecha = estilo(libro, null, false, 10);
            fecha.setDataFormat(libro.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));
            Sheet resumen = libro.createSheet("Resumen");
            Sheet ventasHoja = libro.createSheet("Ventas");
            Sheet comprasHoja = libro.createSheet("Compras");
            Sheet inventarioHoja = libro.createSheet("Inventario");
            escribirResumen(resumen, titulo, encabezado, dinero, desde, hasta, filasVentas, filasCompras);
            escribirVentas(ventasHoja, titulo, encabezado, dinero, fecha, filasVentas);
            escribirCompras(comprasHoja, titulo, encabezado, dinero, fecha, filasCompras);
            escribirInventario(inventarioHoja, titulo, encabezado, dinero, inventario);
            for (Sheet hoja : List.of(resumen, ventasHoja, comprasHoja, inventarioHoja)) {
                hoja.createFreezePane(0, 2);
                hoja.setDisplayGridlines(false);
            }
            libro.write(salida);
            return salida.toByteArray();
        }
    }

    private void escribirResumen(Sheet hoja, CellStyle titulo, CellStyle encabezado, CellStyle dinero,
                                 LocalDate desde, LocalDate hasta, List<Venta> ventas, List<CompraFila> compras) {
        Row rowTitulo = hoja.createRow(0);
        rowTitulo.createCell(0).setCellValue("Punto & Papel");
        rowTitulo.getCell(0).setCellStyle(titulo);
        hoja.createRow(1).createCell(0).setCellValue("Reporte del " + desde + " al " + hasta);
        fila(hoja, 3, encabezado, "Indicador", "Valor");
        BigDecimal ingresos = ventas.stream().map(v -> BigDecimal.valueOf(v.getTotal())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal costo = ventas.stream().filter(v -> v.costoUnitario() != null)
                .map(v -> v.costoUnitario().multiply(BigDecimal.valueOf(v.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal comprasTotal = compras.stream().map(CompraFila::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        long unidadesSinCosto = ventas.stream().filter(v -> v.costoUnitario() == null).mapToLong(Venta::getCantidad).sum();
        filaValor(hoja, 4, "Ingresos por ventas", ingresos, dinero);
        filaValor(hoja, 5, "Costo de ventas registrado", costo, dinero);
        filaValor(hoja, 6, "Utilidad bruta", unidadesSinCosto == 0 ? ingresos.subtract(costo) : null, dinero);
        filaValor(hoja, 7, "Compras de mercancía", comprasTotal, dinero);
        filaValor(hoja, 8, "Unidades vendidas", ventas.stream().mapToLong(Venta::getCantidad).sum(), null);
        filaValor(hoja, 9, "Operaciones de venta", ventas.stream().map(v -> v.getCobroId() == null ? v.getId() : v.getCobroId()).distinct().count(), null);
        filaValor(hoja, 10, "Unidades sin costo registrado", unidadesSinCosto, null);
        filaValor(hoja, 11, "Estado de utilidad", unidadesSinCosto == 0 ? "Completa" : "Pendiente", null);
        ajustar(hoja, 2);
    }

    private void escribirVentas(Sheet hoja, CellStyle titulo, CellStyle encabezado, CellStyle dinero,
                                CellStyle fecha, List<Venta> ventas) {
        Row rowTitulo = hoja.createRow(0); rowTitulo.createCell(0).setCellValue("Ventas"); rowTitulo.getCell(0).setCellStyle(titulo);
        fila(hoja, 1, encabezado, "Fecha", "Cobro", "Producto", "Cantidad", "Precio unitario", "Ingresos", "Costo unitario", "Costo total", "Utilidad bruta", "Estado");
        int fila = 2;
        for (Venta venta : ventas) {
            Row row = hoja.createRow(fila++);
            cell(row, 0, java.util.Date.from(venta.getFecha()), fecha);
            cell(row, 1, (venta.getCobroId() == null ? venta.getId() : venta.getCobroId()).toString(), null);
            cell(row, 2, venta.getNombreProducto(), null); cell(row, 3, venta.getCantidad(), null);
            cell(row, 4, venta.getPrecioUnitario(), dinero); cell(row, 5, venta.getTotal(), dinero);
            if (venta.costoUnitario() == null) { cell(row, 6, "", dinero); cell(row, 7, "", dinero); cell(row, 8, "", dinero); cell(row, 9, "Pendiente", null); }
            else { BigDecimal totalCosto = venta.costoUnitario().multiply(BigDecimal.valueOf(venta.getCantidad())); cell(row, 6, venta.costoUnitario(), dinero); cell(row, 7, totalCosto, dinero); cell(row, 8, BigDecimal.valueOf(venta.getTotal()).subtract(totalCosto), dinero); cell(row, 9, "Completa", null); }
        }
        ajustar(hoja, 10);
    }

    private void escribirCompras(Sheet hoja, CellStyle titulo, CellStyle encabezado, CellStyle dinero,
                                 CellStyle fecha, List<CompraFila> compras) {
        Row rowTitulo = hoja.createRow(0); rowTitulo.createCell(0).setCellValue("Compras"); rowTitulo.getCell(0).setCellStyle(titulo);
        fila(hoja, 1, encabezado, "Fecha", "Proveedor", "Producto", "Cantidad", "Costo unitario", "Total");
        int fila = 2;
        for (CompraFila compra : compras) { Row row = hoja.createRow(fila++); cell(row, 0, java.util.Date.from(compra.fecha()), fecha); cell(row, 1, compra.proveedor(), null); cell(row, 2, compra.producto(), null); cell(row, 3, compra.cantidad(), null); cell(row, 4, compra.costo(), dinero); cell(row, 5, compra.total(), dinero); }
        ajustar(hoja, 6);
    }

    private void escribirInventario(Sheet hoja, CellStyle titulo, CellStyle encabezado, CellStyle dinero, List<InventarioFila> filas) {
        Row rowTitulo = hoja.createRow(0); rowTitulo.createCell(0).setCellValue("Inventario"); rowTitulo.getCell(0).setCellStyle(titulo);
        fila(hoja, 1, encabezado, "Producto", "Categoría", "Existencias", "Stock mínimo", "Costo promedio", "Valor a costo", "Precio de venta", "Valor a precio");
        int fila = 2;
        for (InventarioFila item : filas) { Row row = hoja.createRow(fila++); cell(row, 0, item.nombre(), null); cell(row, 1, item.categoria(), null); cell(row, 2, item.existencias(), null); cell(row, 3, item.minimo(), null); cell(row, 4, item.costo(), dinero); cell(row, 5, item.costo() == null ? null : item.costo().multiply(BigDecimal.valueOf(item.existencias())), dinero); cell(row, 6, item.precio(), dinero); cell(row, 7, item.precio().multiply(BigDecimal.valueOf(item.existencias())), dinero); }
        ajustar(hoja, 8);
    }

    private static CellStyle estilo(Workbook libro, String color, boolean bold, int size) { CellStyle style = libro.createCellStyle(); Font font = libro.createFont(); font.setBold(bold); font.setFontHeightInPoints((short) size); font.setFontName("Arial"); style.setFont(font); if (color != null) { style.setFillForegroundColor(org.apache.poi.ss.usermodel.IndexedColors.GREY_25_PERCENT.getIndex()); style.setFillPattern(FillPatternType.SOLID_FOREGROUND); } return style; }
    private static void fila(Sheet hoja, int numero, CellStyle style, String... valores) { Row row = hoja.createRow(numero); for (int i = 0; i < valores.length; i++) cell(row, i, valores[i], style); }
    private static void filaValor(Sheet hoja, int numero, String etiqueta, Object valor, CellStyle style) { Row row = hoja.createRow(numero); cell(row, 0, etiqueta, null); cell(row, 1, valor, style); }
    private static void cell(Row row, int columna, Object valor, CellStyle style) { Cell cell = row.createCell(columna); if (valor instanceof Number n) cell.setCellValue(n.doubleValue()); else if (valor instanceof java.util.Date date) cell.setCellValue(date); else if (valor != null) cell.setCellValue(valor.toString()); if (style != null) cell.setCellStyle(style); }
    private static void ajustar(Sheet hoja, int columnas) { for (int i = 0; i < columnas; i++) { hoja.autoSizeColumn(i); hoja.setColumnWidth(i, Math.min(hoja.getColumnWidth(i) + 600, 12000)); } }
}
