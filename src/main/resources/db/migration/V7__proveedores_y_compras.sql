CREATE TABLE proveedores (
    id UUID PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL CHECK (trim(nombre) <> ''),
    contacto VARCHAR(160) NOT NULL DEFAULT ''
);
CREATE UNIQUE INDEX proveedores_nombre_unico ON proveedores(lower(nombre));

ALTER TABLE productos ADD COLUMN costo_promedio NUMERIC(20,8) CHECK (costo_promedio > 0);
ALTER TABLE ventas ADD COLUMN costo_unitario NUMERIC(20,8) CHECK (costo_unitario > 0);

CREATE TABLE compras (
    id UUID PRIMARY KEY,
    proveedor_id UUID NOT NULL REFERENCES proveedores(id),
    producto_id UUID NOT NULL REFERENCES productos(id),
    proveedor VARCHAR(120) NOT NULL,
    producto VARCHAR(255) NOT NULL,
    cantidad INTEGER NOT NULL CHECK (cantidad > 0),
    costo_unitario NUMERIC(14,2) NOT NULL CHECK (costo_unitario > 0),
    fecha TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX compras_fecha ON compras(fecha DESC);
