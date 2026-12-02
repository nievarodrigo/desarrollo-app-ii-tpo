-- Stock real (DEF-16): el catálogo JSON es sólo la carga inicial; lo disponible vive acá y se descuenta
-- en la misma transacción que crea el pedido. El CHECK impide quedar en negativo aun ante una carrera.
CREATE TABLE stock_producto (
    id_producto BIGINT  PRIMARY KEY,
    disponible  INTEGER NOT NULL CHECK (disponible >= 0)
);
