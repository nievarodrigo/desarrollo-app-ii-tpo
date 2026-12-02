-- "Mis pedidos": fecha de alta para ordenar el historial e índice por dueño (la consulta filtra por cliente).
ALTER TABLE pedido ADD COLUMN creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL;
CREATE INDEX idx_pedido_cliente ON pedido(cliente);
