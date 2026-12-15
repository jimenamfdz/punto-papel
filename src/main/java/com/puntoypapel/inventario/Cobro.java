package com.puntoypapel.inventario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cobros")
public class Cobro {
    @Id @GeneratedValue
    private UUID id;
    @Column(precision = 16, scale = 2, nullable = false)
    private BigDecimal total;
    @Column(precision = 16, scale = 2, nullable = false)
    private BigDecimal recibido;
    private Instant fecha;

    protected Cobro() {}

    public Cobro(BigDecimal total, BigDecimal recibido) {
        this.total = total;
        this.recibido = recibido;
        this.fecha = Instant.now();
    }

    public UUID getId() { return id; }
    public Instant getFecha() { return fecha; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getRecibido() { return recibido; }
    public BigDecimal getCambio() { return recibido.subtract(total); }
}
