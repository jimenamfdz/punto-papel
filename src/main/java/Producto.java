package com.puntoypapel.inventario;

import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "productos")
public class Producto {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(nullable = false)
    private String nombre;
    @Column(nullable = false)
    private double precio;
    @Column(nullable = false)
    private int existencias;
    @Column(precision = 20, scale = 8)
    private BigDecimal costoPromedio;
    @Column(nullable = false, length = 100)
    private String categoria;
    @Column(name = "stock_minimo", nullable = false)
    private int stockMinimo;

    protected Producto() {
        // Requerido por JPA para recuperar productos de la base de datos.
    }

    public Producto(String nombre, double precio, int existencias) {
        this(nombre, precio, existencias, "");
    }

    public Producto(String nombre, double precio, int existencias, String categoria) {
        actualizar(nombre, precio, existencias, categoria);
    }

    public void actualizar(String nombre, double precio, int existencias) {
        actualizar(nombre, precio, existencias, categoria);
    }

    public void actualizar(String nombre, double precio, int existencias, String categoria) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío.");
        }
        if (existencias < 0) {
            throw new IllegalArgumentException("Las existencias no pueden ser negativas.");
        }
        if (!Double.isFinite(precio) || precio <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor que cero.");
        }
        String categoriaLimpia = categoria == null ? "" : categoria.trim();
        if (categoriaLimpia.length() > 100) {
            throw new IllegalArgumentException("La categoría no puede superar los 100 caracteres.");
        }
        this.nombre = nombre;
        this.precio = precio;
        if (existencias > this.existencias) costoPromedio = null;
        this.existencias = existencias;
        this.categoria = categoriaLimpia;
    }

    public UUID getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public int getExistencias() {
        return existencias;
    }

    public double getPrecio() {
        return precio;
    }

    @com.fasterxml.jackson.annotation.JsonInclude(
            com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    public String getCategoria() {
        return categoria;
    }

    @com.fasterxml.jackson.annotation.JsonInclude(
            com.fasterxml.jackson.annotation.JsonInclude.Include.NON_DEFAULT)
    public int getStockMinimo() {
        return stockMinimo;
    }

    public void configurarStockMinimo(int stockMinimo) {
        if (stockMinimo < 0) {
            throw new IllegalArgumentException("El stock mínimo no puede ser negativo.");
        }
        this.stockMinimo = stockMinimo;
    }

    public boolean tieneStockBajo() {
        return existencias <= stockMinimo;
    }

    BigDecimal costoPromedio() { return costoPromedio; }

    private static void validarCosto(BigDecimal costo) {
        if (costo == null || costo.signum() <= 0 || costo.scale() > 2 || costo.precision() - costo.scale() > 12) {
            throw new IllegalArgumentException("Ingresa un costo positivo con hasta dos decimales.");
        }
    }

    void establecerCostoInicial(BigDecimal costo) {
        validarCosto(costo);
        if (existencias == 0 || costoPromedio != null) {
            throw new IllegalArgumentException("Solo se puede asignar el costo inicial a existencias sin costo.");
        }
        costoPromedio = costo;
    }

    void recibirCompra(int cantidad, BigDecimal costo) {
        validarCosto(costo);
        if (cantidad <= 0 || cantidad > Integer.MAX_VALUE - existencias) {
            throw new IllegalArgumentException("Revisa la cantidad de unidades recibidas.");
        }
        if (existencias > 0 && costoPromedio == null) {
            throw new IllegalArgumentException("Registra primero el costo de las existencias actuales.");
        }
        BigDecimal anterior = existencias == 0 ? BigDecimal.ZERO : costoPromedio.multiply(BigDecimal.valueOf(existencias));
        costoPromedio = anterior.add(costo.multiply(BigDecimal.valueOf(cantidad)))
                .divide(BigDecimal.valueOf(existencias + cantidad), 8, RoundingMode.HALF_UP);
        existencias += cantidad;
    }

    public void agregarExistencias(int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad a agregar debe ser mayor que cero.");
        }
        actualizar(nombre, precio, Math.addExact(existencias, cantidad));
    }

    public void vender(int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        if (cantidad > existencias) {
            throw new IllegalArgumentException("No hay suficientes existencias.");
        }
        existencias = existencias - cantidad;
    }
}
