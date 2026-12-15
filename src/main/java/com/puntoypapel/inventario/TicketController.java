package com.puntoypapel.inventario;

import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TicketController {
    private final VentaRepository ventas;
    private final CobroRepository cobros;

    public TicketController(VentaRepository ventas, CobroRepository cobros) {
        this.ventas = ventas;
        this.cobros = cobros;
    }

    @GetMapping(value = "/api/ventas/{id}/ticket", produces = MediaType.APPLICATION_PDF_VALUE)
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> ticket(@PathVariable("id") UUID id) {
        Cobro cobro = cobros.findById(id).orElse(null);
        List<Venta> lineas = cobro == null
                ? ventas.findById(id).filter(v -> v.getCobroId() == null).stream().toList()
                : ventas.findByCobroIdOrderByNombreProductoAscIdAsc(id);
        if (lineas.isEmpty()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"ticket-" + id + ".pdf\"")
                .body(TicketPdf.generar(id, cobro, lineas));
    }
}
