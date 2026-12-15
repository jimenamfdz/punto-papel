package com.puntoypapel.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/compras")
public class CompraController {
    private final JdbcTemplate db;
    private final ProductoRepository productos;

    public CompraController(JdbcTemplate db, ProductoRepository productos) {
        this.db = db;
        this.productos = productos;
    }

    public record Proveedor(UUID id, String nombre, String contacto) {}
    public record Entrada(UUID proveedorId, UUID productoId, BigDecimal cantidad, BigDecimal costoUnitario) {}
    public record Costo(UUID productoId, BigDecimal costoUnitario) {}
    public record Articulo(UUID id, String nombre, int existencias, BigDecimal costoPromedio) {}
    public record Compra(UUID id, String proveedor, String producto, int cantidad,
                         BigDecimal costoUnitario, BigDecimal total, Instant fecha) {}

    @GetMapping("/proveedores")
    public List<Proveedor> proveedores() {
        return db.query("SELECT * FROM proveedores ORDER BY lower(nombre)", (rs, i) ->
                new Proveedor(rs.getObject("id", UUID.class), rs.getString("nombre"), rs.getString("contacto")));
    }

    @PostMapping("/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public Proveedor crear(@RequestBody Proveedor datos) {
        return guardar(null, datos);
    }

    @PutMapping("/proveedores/{id}")
    public Proveedor editar(@PathVariable("id") UUID id, @RequestBody Proveedor datos) {
        return guardar(id, datos);
    }

    private Proveedor guardar(UUID id, Proveedor datos) {
        String nombre = datos.nombre() == null ? "" : datos.nombre().strip();
        String contacto = datos.contacto() == null ? "" : datos.contacto().strip();
        if (nombre.isEmpty() || nombre.length() > 120 || contacto.length() > 160) {
            throw new IllegalArgumentException("Revisa el nombre y el contacto del proveedor.");
        }
        try {
            if (id == null) {
                id = UUID.randomUUID();
                db.update("INSERT INTO proveedores(id,nombre,contacto) VALUES (?,?,?)", id, nombre, contacto);
            } else if (db.update("UPDATE proveedores SET nombre=?, contacto=? WHERE id=?", nombre, contacto, id) == 0) {
                throw new IllegalArgumentException("Proveedor no encontrado.");
            }
        } catch (DuplicateKeyException error) {
            throw new IllegalArgumentException("Ya existe un proveedor con ese nombre.");
        }
        return new Proveedor(id, nombre, contacto);
    }

    @GetMapping("/productos")
    public List<Articulo> costos() {
        return db.query("SELECT id,nombre,existencias,costo_promedio FROM productos ORDER BY lower(nombre),id",
                (rs, i) -> new Articulo(rs.getObject(1, UUID.class), rs.getString(2), rs.getInt(3), rs.getBigDecimal(4)));
    }

    private Producto bloquear(UUID id) {
        if (id == null) throw new IllegalArgumentException("Selecciona un producto.");
        return productos.bloquearPorId(id).orElseThrow(() -> new IllegalArgumentException("Producto no encontrado."));
    }

    @PatchMapping("/costo-inicial")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inicializar(@RequestBody Costo datos) {
        bloquear(datos.productoId()).establecerCostoInicial(datos.costoUnitario());
    }

    @PostMapping
    @Transactional
    @ResponseStatus(HttpStatus.CREATED)
    public Compra registrar(@RequestBody Entrada entrada) {
        int cantidad;
        try {
            cantidad = entrada.cantidad() == null ? 0 : entrada.cantidad().intValueExact();
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("La cantidad debe ser un entero positivo.");
        }
        String proveedor = db.query("SELECT nombre FROM proveedores WHERE id=?", (rs, i) -> rs.getString(1),
                entrada.proveedorId()).stream().findFirst().orElseThrow(() ->
                        new IllegalArgumentException("Selecciona un proveedor válido."));
        Producto producto = bloquear(entrada.productoId());
        producto.recibirCompra(cantidad, entrada.costoUnitario());
        return db.queryForObject("""
                INSERT INTO compras(id,proveedor_id,producto_id,proveedor,producto,cantidad,costo_unitario)
                VALUES (?,?,?,?,?,?,?) RETURNING *
                """, this::leer, UUID.randomUUID(), entrada.proveedorId(), producto.getId(),
                proveedor, producto.getNombre(), cantidad, entrada.costoUnitario());
    }

    @GetMapping
    public List<Compra> historial() {
        return db.query("SELECT * FROM compras ORDER BY fecha DESC, id LIMIT 50", this::leer);
    }

    private Compra leer(java.sql.ResultSet rs, int fila) throws java.sql.SQLException {
        BigDecimal costo = rs.getBigDecimal("costo_unitario");
        int cantidad = rs.getInt("cantidad");
        return new Compra(rs.getObject("id", UUID.class), rs.getString("proveedor"), rs.getString("producto"),
                cantidad, costo, costo.multiply(BigDecimal.valueOf(cantidad)), rs.getTimestamp("fecha").toInstant());
    }
}
