package com.puntoypapel.inventario;

import java.util.UUID;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductoRepository extends JpaRepository<Producto, UUID>, AlmacenProductos {
    @Query("select p from Producto p where p.existencias <= p.stockMinimo order by p.existencias, p.nombre, p.id")
    java.util.List<Producto> stockBajo();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = ?1")
    Optional<Producto> bloquearPorId(UUID id);
}
