-- Buzón de la DLQ persistente (DEF-21). Antes vivía en memoria: si el servidor se reiniciaba después de que
-- un mensaje llegara a la DLQ, el ADMIN perdía el registro y el pedido quedaba PENDIENTE sin forma de reprocesarlo.
CREATE TABLE mensaje_muerto (
    id_mensaje  VARCHAR(200)  PRIMARY KEY,
    cola_origen VARCHAR(200),
    recibido    TIMESTAMP     NOT NULL,
    cuerpo      VARCHAR(2001),
    id_pedido   VARCHAR(36)
);
CREATE INDEX idx_mensaje_muerto_recibido ON mensaje_muerto (recibido);
