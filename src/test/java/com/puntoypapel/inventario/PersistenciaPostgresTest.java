package com.puntoypapel.inventario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Se ejecuta únicamente contra la base de pruebas, nunca contra punto_papel.
@EnabledIfEnvironmentVariable(named = "DB_INTEGRATION_TEST_URL",
        matches = "jdbc:postgresql://[^/]+/punto_papel_test")
class PersistenciaPostgresTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    private ServletWebServerApplicationContext iniciarAplicacion() {
        return (ServletWebServerApplicationContext) new SpringApplicationBuilder(PuntoPapelApplication.class)
                .run("--server.port=0", "--server.address=127.0.0.1",
                        "--ADMIN_INICIAL_USUARIO=admin", "--ADMIN_INICIAL_PASSWORD=secreto123",
                        "--spring.datasource.url=" + System.getenv("DB_INTEGRATION_TEST_URL"),
                        "--spring.main.banner-mode=off", "--logging.level.root=WARN");
    }

    private HttpResponse<String> peticion(ServletWebServerApplicationContext app,
                                          String metodo, String ruta, String cuerpo) throws Exception {
        return peticionComo(app, metodo, ruta, cuerpo, "admin:secreto123");
    }

    private HttpResponse<String> peticionComo(ServletWebServerApplicationContext app,
            String metodo, String ruta, String cuerpo, String credenciales) throws Exception {
        var constructor = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + app.getWebServer().getPort() + ruta))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json");
        if (credenciales != null) {
            constructor.header("Authorization", "Basic " + Base64.getEncoder().encodeToString(
                    credenciales.getBytes()));
        }
        var request = constructor.method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(cuerpo)).build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> peticionSinCredenciales(ServletWebServerApplicationContext app,
                                                         String metodo, String ruta) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + app.getWebServer().getPort() + ruta))
                .timeout(Duration.ofSeconds(15))
                .method(metodo, HttpRequest.BodyPublishers.noBody()).build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void conservaProductoYActualizacionTrasReiniciarAplicacion() throws Exception {
        String nombre = "Cuaderno prueba " + UUID.randomUUID();
        String id;
        JsonNode registrado;
        try (var app = iniciarAplicacion()) {
            assertEquals(200, peticionSinCredenciales(app, "GET", "/v3/api-docs").statusCode());
            for (String ruta : new String[]{"/", "/styles.css", "/app.js"}) {
                assertEquals(200, peticionSinCredenciales(app, "GET", ruta).statusCode(), ruta);
            }
            assertEquals(401, peticionSinCredenciales(app, "GET", "/api/productos").statusCode());
            String alta = mapper.writeValueAsString(new UsuarioRequest("otra", "prueba123", Rol.ADMIN));
            String vendedor = mapper.writeValueAsString(new UsuarioRequest("caja", "prueba123", Rol.VENDEDOR));
            String ruta = "/api/usuarios";
            assertEquals(401, peticionComo(app, "POST", ruta, alta, null).statusCode());
            assertEquals(401, peticionComo(app, "POST", ruta, vendedor, null).statusCode());
            assertEquals(201, peticion(app, "POST", ruta, vendedor).statusCode());
            assertEquals(403, peticionComo(app, "POST", ruta, alta, "caja:prueba123").statusCode());
            assertEquals(201, peticion(app, "POST", ruta, alta).statusCode());
            assertEquals(3, app.getBean(UsuarioRepository.class).count());
            var respuesta = peticion(app, "POST", "/api/productos",
                    mapper.writeValueAsString(new ProductoRequest(nombre, 20.0, 10, "Escolar")));
            assertEquals(201, respuesta.statusCode());
            registrado = mapper.readTree(respuesta.body());
            id = registrado.get("id").asText();
        }

        JsonNode actualizado;
        try (var app = iniciarAplicacion()) {
            var consulta = peticion(app, "GET", "/api/productos/" + id, null);
            assertEquals(200, consulta.statusCode());
            assertEquals(registrado, mapper.readTree(consulta.body()));

            var respuesta = peticion(app, "PUT", "/api/productos/" + id,
                    mapper.writeValueAsString(new ProductoRequest(nombre + " actualizado", 45.5, 3)));
            assertEquals(200, respuesta.statusCode());
            actualizado = mapper.readTree(respuesta.body());
            assertEquals(id, actualizado.get("id").asText());
            assertEquals("Escolar", actualizado.get("categoria").asText());
            assertEquals(45.5, actualizado.get("precio").asDouble());
            assertEquals(3, actualizado.get("existencias").asInt());
        }

        try (var app = iniciarAplicacion()) {
            try {
                var consulta = peticion(app, "GET", "/api/productos/" + id, null);
                assertEquals(200, consulta.statusCode());
                assertEquals(actualizado, mapper.readTree(consulta.body()));

                var invalida = peticion(app, "PUT", "/api/productos/" + id,
                        mapper.writeValueAsString(new ProductoRequest("No guardar", -1.0, 7)));
                assertEquals(400, invalida.statusCode());
                assertEquals(actualizado, mapper.readTree(
                        peticion(app, "GET", "/api/productos/" + id, null).body()));
                var lista = mapper.readTree(peticion(app, "GET", "/api/productos", null).body());
                int coincidencias = 0;
                for (JsonNode producto : lista) {
                    if (producto.get("id").asText().equals(id)) {
                        assertEquals(actualizado, producto);
                        coincidencias++;
                    }
                }
                assertEquals(1, coincidencias);
                assertEquals(404, peticion(app, "GET", "/api/productos/" + UUID.randomUUID(), null).statusCode());

                var venta = peticion(app, "POST", "/api/ventas/productos/" + id, "{\"cantidad\":2}");
                assertEquals(201, venta.statusCode());
                assertEquals(id, mapper.readTree(venta.body()).get("productoId").asText());
                assertEquals(2, mapper.readTree(venta.body()).get("cantidad").asInt());
                assertEquals(91.0, mapper.readTree(venta.body()).get("total").asDouble());
                var ventas = peticion(app, "GET", "/api/ventas", null);
                assertEquals(200, ventas.statusCode());
                assertEquals(1, mapper.readTree(ventas.body()).size());
                verificarTicket(app, mapper.readTree(venta.body()).get("id").asText());
                probarCarrito(app, id);
                probarCompras(app, id);
                verificarReporte(app);

            } finally {
                app.getBean(VentaRepository.class).deleteAll();
                app.getBean(CobroRepository.class).deleteAll();
                app.getBean(ProductoRepository.class).deleteById(UUID.fromString(id));
                app.getBean(UsuarioRepository.class).deleteAll();
            }
        }
    }

    private void verificarTicket(ServletWebServerApplicationContext app, String id) throws Exception {
        String ruta = "/api/ventas/" + id + "/ticket";
        assertEquals(401, peticionSinCredenciales(app, "GET", ruta).statusCode());
        assertEquals(404, peticion(app, "GET", "/api/ventas/" + UUID.randomUUID() + "/ticket", null).statusCode());
        for (String usuario : new String[]{"admin:secreto123", "caja:prueba123"}) {
            var respuesta = peticionComo(app, "GET", ruta, null, usuario);
            assertEquals(200, respuesta.statusCode());
            assertEquals("application/pdf", respuesta.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("%PDF-", respuesta.body().substring(0, 5));
        }
    }

    private void probarCarrito(ServletWebServerApplicationContext app, String id) throws Exception {
        var alta = peticion(app, "POST", "/api/productos",
                mapper.writeValueAsString(new ProductoRequest("Goma", 0.10, 4)));
        String goma = mapper.readTree(alta.body()).get("id").asText();
        String ruta = "/api/ventas/carrito";
        String compra = """
                {"articulos":[{"productoId":"%s","cantidad":1},{"productoId":"%s","cantidad":2},
                  {"productoId":"%s","cantidad":1}],"recibido":50,"totalEsperado":45.80}
                """.formatted(id, goma, goma);
        try {
            assertEquals(401, peticionComo(app, "POST", ruta, compra, null).statusCode());
            for (String invalida : new String[]{compra.replace("50,", "45,"),
                    compra.replace("45.80", "46.00"), compra.replace(":2}", ":4}")}) {
                assertEquals(400, peticion(app, "POST", ruta, invalida).statusCode());
            }
            AlmacenProductos productos = app.getBean(ProductoRepository.class);
            assertEquals(1, productos.findById(UUID.fromString(id)).orElseThrow().getExistencias());
            assertEquals(4, productos.findById(UUID.fromString(goma)).orElseThrow().getExistencias());
            assertEquals(0, app.getBean(CobroRepository.class).count());
            var cobro = peticionComo(app, "POST", ruta, compra, "caja:prueba123");
            assertEquals(201, cobro.statusCode(), cobro.body());
            var ticket = mapper.readTree(cobro.body());
            verificarTicket(app, ticket.get("id").asText());
            assertEquals(45.80, ticket.get("total").asDouble());
            assertEquals(4.20, ticket.get("cambio").asDouble());
            assertEquals(0, productos.findById(UUID.fromString(id)).orElseThrow().getExistencias());
            var resumen = mapper.readTree(peticion(app, "GET", "/api/ventas/resumen", null).body());
            assertEquals(2, resumen.get("totalVentas").asInt());
            assertEquals(136.80, resumen.get("importeTotal").asDouble());
            assertEquals(6, resumen.get("unidadesVendidas").asInt());
            assertEquals(401, peticionSinCredenciales(app, "GET", "/api/panel").statusCode());
            assertEquals(403, peticionComo(app, "GET", "/api/panel", null, "caja:prueba123").statusCode());
            var panel = mapper.readTree(peticion(app, "GET", "/api/panel", null).body());
            assertEquals(7, panel.get("dias").size());
            var hoy = panel.get("dias").get(6);
            assertEquals(136.80, hoy.get("ingresos").asDouble());
            assertEquals(2, hoy.get("operaciones").asInt());
            assertEquals(6, hoy.get("unidades").asInt());
            assertEquals(2, panel.get("destacados").size());
            assertEquals(id, panel.get("alertas").get(0).get("id").asText());
            String ultima = """
                    {"articulos":[{"productoId":"%s","cantidad":1}],"recibido":0.10}
                    """.formatted(goma);
            try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var a = executor.submit(() -> peticion(app, "POST", ruta, ultima).statusCode());
                var b = executor.submit(() -> peticion(app, "POST", ruta, ultima).statusCode());
                assertEquals(java.util.List.of(201, 400), java.util.stream.Stream.of(a.get(), b.get()).sorted().toList());
            }
            assertEquals(0, productos.findById(UUID.fromString(goma)).orElseThrow().getExistencias());
            assertEquals(2, app.getBean(CobroRepository.class).count());
        } finally {
            app.getBean(VentaRepository.class).deleteAll();
            app.getBean(ProductoRepository.class).deleteById(UUID.fromString(goma));
        }
    }

    private void probarCompras(ServletWebServerApplicationContext app, String id) throws Exception {
        String ruta = "/api/compras";
        String alta = """
                {"nombre":"Distribuidora Escolar","contacto":"Sucursal centro"}
                """;
        for (String recurso : new String[]{ruta, ruta + "/productos", ruta + "/proveedores"}) {
            assertEquals(401, peticionSinCredenciales(app, "GET", recurso).statusCode());
            assertEquals(403, peticionComo(app, "GET", recurso, null, "caja:prueba123").statusCode());
        }
        assertEquals(403, peticionComo(app, "POST", ruta + "/proveedores", alta, "caja:prueba123").statusCode());
        var proveedor = peticion(app, "POST", ruta + "/proveedores", alta);
        assertEquals(201, proveedor.statusCode(), proveedor.body());
        UUID pid = UUID.fromString(mapper.readTree(proveedor.body()).get("id").asText());
        String compra = """
                {"proveedorId":"%s","productoId":"%s","cantidad":4,"costoUnitario":15.25}
                """.formatted(pid, id);
        try {
            assertEquals(400, peticion(app, "POST", ruta + "/proveedores", alta).statusCode());
            assertEquals(403, peticionComo(app, "POST", ruta, compra, "caja:prueba123").statusCode());
            assertEquals(400, peticion(app, "POST", ruta, compra.replace(":4,", ":1.5,")).statusCode());
            var entrada = peticion(app, "POST", ruta, compra);
            assertEquals(201, entrada.statusCode(), entrada.body());
            assertEquals(61, mapper.readTree(entrada.body()).get("total").asDouble());
            assertEquals(1, mapper.readTree(peticion(app, "GET", ruta, null).body()).size());
            var producto = peticionComo(app, "GET", "/api/productos/" + id, null, "caja:prueba123");
            assertEquals(4, mapper.readTree(producto.body()).get("existencias").asInt());
            assertEquals(false, producto.body().contains("costoPromedio"));
            var venta = peticion(app, "POST", "/api/ventas/productos/" + id, "{\"cantidad\":2}");
            assertEquals(201, venta.statusCode());
            assertEquals(false, venta.body().contains("costoUnitario"));
            String carrito = """
                    {"articulos":[{"productoId":"%s","cantidad":1}],"recibido":50}
                    """.formatted(id);
            assertEquals(201, peticion(app, "POST", "/api/ventas/carrito", carrito).statusCode());
            var hoy = mapper.readTree(peticion(app, "GET", "/api/panel", null).body()).get("dias").get(6);
            assertEquals(90.75, hoy.get("utilidadBruta").asDouble());
            assertEquals(0, hoy.get("unidadesSinCosto").asInt());
        } finally {
            var db = app.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
            db.update("DELETE FROM compras WHERE proveedor_id=?", pid);
            db.update("DELETE FROM proveedores WHERE id=?", pid);
        }
    }

    private void verificarReporte(ServletWebServerApplicationContext app) throws Exception {
        var sinCredenciales = peticionSinCredenciales(app, "GET", "/api/reportes/exportar");
        assertEquals(401, sinCredenciales.statusCode());
        var respuesta = peticionBinaria(app, "GET", "/api/reportes/exportar?desde=2026-12-01&hasta=2026-12-31", "admin:secreto123");
        assertEquals(200, respuesta.statusCode());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                respuesta.headers().firstValue("Content-Type").orElseThrow().split(";")[0]);
        assertTrue(respuesta.headers().firstValue("Content-Disposition").orElseThrow().contains("reporte-punto-papel"));
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new ByteArrayInputStream(respuesta.body()))) {
            assertEquals(java.util.List.of("Resumen", "Ventas", "Compras", "Inventario"),
                    java.util.stream.IntStream.range(0, libro.getNumberOfSheets()).mapToObj(libro::getSheetName).toList());
            assertEquals("Ingresos por ventas", libro.getSheet("Resumen").getRow(4).getCell(0).getStringCellValue());
            assertEquals("Ventas", libro.getSheet("Ventas").getRow(0).getCell(0).getStringCellValue());
            assertEquals("Compras", libro.getSheet("Compras").getRow(0).getCell(0).getStringCellValue());
            assertEquals("Inventario", libro.getSheet("Inventario").getRow(0).getCell(0).getStringCellValue());
        }
    }

    private HttpResponse<byte[]> peticionBinaria(ServletWebServerApplicationContext app,
            String metodo, String ruta, String credenciales) throws Exception {
        var constructor = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + app.getWebServer().getPort() + ruta))
                .timeout(Duration.ofSeconds(15));
        if (credenciales != null) {
            constructor.header("Authorization", "Basic " + Base64.getEncoder().encodeToString(
                    credenciales.getBytes()));
        }
        var request = constructor.method(metodo, HttpRequest.BodyPublishers.noBody()).build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }
}
