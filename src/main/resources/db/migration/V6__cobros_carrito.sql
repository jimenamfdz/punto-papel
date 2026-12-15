CREATE TABLE cobros (
    id UUID PRIMARY KEY,
    total NUMERIC(16,2) NOT NULL CHECK (total > 0),
    recibido NUMERIC(16,2) NOT NULL CHECK (recibido >= total),
    fecha TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE ventas ADD COLUMN cobro_id UUID REFERENCES cobros(id);
CREATE UNIQUE INDEX idx_ventas_cobro_producto ON ventas(cobro_id, producto_id)
    WHERE cobro_id IS NOT NULL;
