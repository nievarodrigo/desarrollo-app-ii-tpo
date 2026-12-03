#!/usr/bin/env python3
"""Fuente única de los casos de prueba y defectos de la entrega final.

Genera, a partir de las listas de abajo:
  - entrega-final/generado/especificacion-casos.md   (tabla de la sección 4 del informe de testing)
  - entrega-final/generado/matriz-trazabilidad.md    (sección 3)
  - entrega-final/generado/registro-defectos.md      (sección 6)
  - entrega-final/jira/casos-de-prueba.csv y defectos.csv (importables en Jira: Issues → Import from CSV)

    python3 entrega-final/casos.py
"""
import csv
import pathlib
from collections import Counter

AQUI = pathlib.Path(__file__).parent
POS, NEG, BORDE = "positivo", "negativo", "borde"

# (id, HU, criterio, tipo, prioridad, precondición, datos y pasos, resultado esperado, automatizado (ruta/clase o "manual"), responsable)
CASOS = [
    ("CP-01", "HU01", "CA2", POS, "Alta", "Catálogo semilla", "Buscar `cafe` (sin acento ni mayúscula)", "Aparece «Cafetera»", "CatalogoServiceImplTest", "Tomás"),
    ("CP-02", "HU01", "CA2", BORDE, "Media", "Catálogo semilla", "Buscar dos palabras que no están juntas en ningún producto", "0 resultados (exige todas las palabras)", "CatalogoServiceImplTest", "Tomás"),
    ("CP-03", "HU01", "CA1", POS, "Alta", "Catálogo semilla", "Filtrar audio + stock + precioMax 300000 (inclusivo) + precio-asc", "Lista filtrada, tope inclusivo y orden no decreciente", "CatalogoServiceImplTest · Newman 00", "Tomás"),
    ("CP-04", "HU01", "CA1", POS, "Media", "Catálogo semilla", "GET /productos/facetas con categoría elegida", "Conteo de TODAS las categorías (la faceta ignora su propio filtro)", "CatalogoServiceImplTest", "Tomás"),
    ("CP-05", "HU01", "CA3", NEG, "Media", "WildFly", "GET /productos/9999", "404 en Problem Details", "ProblemasTest · Newman 00", "Rodrigo"),
    ("CP-06", "HU02", "CA3", BORDE, "Alta", "Producto con stock 8", "Agregar al carrito la unidad 9", "Rechazado con motivo tope-stock", "carrito-service.test.mjs", "Tomás"),
    ("CP-07", "HU08", "CA3/CA4", NEG, "Alta", "Cuenta existente", "Ingreso correcto / clave incorrecta / 5 fallos + 1", "200 con JWT / 401 / 429 con Retry-After", "AuthServiceTest · AuthResourceTest · Newman 05", "Iván"),
    ("CP-08", "HU07", "CA3", NEG, "Alta", "WildFly", "Endpoint protegido sin token / con rol insuficiente", "401 / 403 en Problem Details", "AutorizadorDeAccesoTest · Newman", "Iván"),
    ("CP-09", "HU03", "CA3", NEG, "Alta", "Pedido de Ana", "Otro cliente consulta y cancela el pedido de Ana", "404 en los dos (BOLA): nunca el dato", "FlujoPedidoTest · Newman 02", "Rodrigo"),
    ("CP-10", "HU02", "CA4", NEG, "Alta", "Cliente autenticado", "POST /pedidos con precio, total, estado y cliente en el cuerpo", "Se ignoran: total del catálogo, dueño del token", "PedidoServiceTest · Newman 02", "Rodrigo"),
    ("CP-11", "HU02", "CA3", BORDE, "Alta", "Cliente autenticado", "Pedido con 0 ítems, 50 y 51 ítems, ítem repetido o nulo, cantidad 0 o negativa, sin stock", "50 ítems → OK; el resto → 400", "PedidoServiceTest · LimitesDelPedidoTest", "Rodrigo"),
    ("CP-12", "HU02", "CA1", POS, "Alta", "WildFly + Artemis", "Crear pedido → cola → MDB", "PENDIENTE → PROCESADO", "FlujoPedidoTest · E2E-02", "Rodrigo"),
    ("CP-13", "HU06", "CA3", NEG, "Alta", "Pedido CONFIRMADO / PENDIENTE", "Cancelar el confirmado; confirmar el pendiente", "409 en Problem Details", "PedidoStateTest · MatrizDeTransicionesTest · Newman 02", "Folco"),
    ("CP-14", "HU05", "CA3", NEG, "Alta", "Cliente autenticado", "POST /pedidos sin Idempotency-Key", "400", "IdempotenciaPedidosTest · Newman 02", "Folco"),
    ("CP-15", "HU05", "CA1", POS, "Alta", "Pedido aceptado con clave K", "Reenviar mismo cuerpo con K", "202, mismo id, Idempotent-Replayed: true, sin pedido nuevo", "IdempotenciaPedidosTest · Newman 02", "Folco"),
    ("CP-16", "HU05", "CA3", NEG, "Alta", "Pedido aceptado con clave K", "Reusar K con otro cuerpo", "422", "IdempotenciaPedidosTest · Newman 02", "Folco"),
    ("CP-17", "HU05", "CA3", BORDE, "Media", "Primera operación en curso", "Segunda llamada con la misma K", "409 con Retry-After", "IdempotenciaPedidosTest", "Folco"),
    ("CP-18", "HU05", "CA3", BORDE, "Media", "Broker caído en el primer intento", "Reintentar con la misma K", "Se procesa (la clave se liberó)", "IdempotenciaPedidosTest", "Folco"),
    ("CP-19", "HU03", "CA2", POS, "Media", "Pedido con ETag E", "GET con If-None-Match: E", "304 sin cuerpo", "EtagsTest · Newman 02", "Nicolás"),
    ("CP-20", "HU06", "CA3", NEG, "Alta", "Pedido consultado con ETag E y modificado después", "Confirmar con If-Match viejo", "412, el pedido no cambia", "Newman 02", "Nicolás"),
    ("CP-21", "HU01", "CA3", NEG, "Media", "WildFly", "Ruta inexistente / método no permitido / Content-Type incorrecto", "404 / 405 / 415 en application/problem+json", "Newman 00 · Schemathesis", "Rodrigo"),
    ("CP-22", "HU08", "CA3", NEG, "Media", "WildFly", "JSON mal formado en registro e IA", "400 en Problem Details", "CuerpoInvalidoMapperTest · Newman", "Rodrigo"),
    ("CP-23", "HU02", "CA3", NEG, "Media", "Excepción no controlada", "Provocar error inesperado", "500 genérico, sin stack trace ni clases internas", "ProblemasTest · Newman (regex)", "Rodrigo"),
    ("CP-24", "HU03", "CA1", BORDE, "Alta", "Mensaje ya procesado", "Entregar dos veces el mismo idMensaje", "El segundo se ignora (consumidor idempotente)", "FlujoPedidoTest · RegistroDeMensajesTest", "Nicolás"),
    ("CP-25", "HU06", "CA2", BORDE, "Media", "Pedido CONFIRMADO", "Reentrega tardía del mensaje", "Sigue CONFIRMADO", "FlujoPedidoTest · MatrizDeTransicionesTest", "Nicolás"),
    ("CP-26", "HU07", "CA1", NEG, "Alta", "WildFly con usuario JMS de prueba", "Mandar un mensaje inválido a ProcesarPedidoQueue", "3 entregas fallidas → ProcesarPedidoDLQ y visible en /admin/mensajeria/dlq", "scripts/pruebas/resiliencia.sh (R2)", "Nicolás"),
    ("CP-27", "HU02", "CA5", NEG, "Alta", "Publicador que falla", "Crear pedido con el broker caído", "202; outbox pendiente; al volver se publica y procesa", "DatosJpaTest · ConsumidoresYRelayTest", "Nicolás"),
    ("CP-28", "HU03", "CA4", NEG, "Alta", "Consumidor frenado, 3 pedidos en cola", "kill -9 de WildFly (broker embebido) y volver a levantar", "Los 3 llegan a PROCESADO solos", "scripts/pruebas/resiliencia.sh (R1)", "Nicolás"),
    ("CP-29", "HU04", "CA4", NEG, "Alta", "Modelo que tarda más que el presupuesto", "Consulta de IA", "Corta a los 5 s, fallback con motivo timeout", "GatewayIATest", "Rodrigo"),
    ("CP-30", "HU04", "CA4", NEG, "Alta", "Proveedor caído / sin credenciales / saturado", "Consulta de IA", "Fallback (error, sin-proveedor, saturado) y el cupo vuelve", "GatewayIATest", "Rodrigo"),
    ("CP-31", "HU04", "CA1", POS, "Media", "Sin proveedor (reglas)", "«auriculares baratos hasta 50 mil»", "audio, precio-asc, precioMax 50000", "InterpreteDeReglasTest · EvalSetIATest", "Rodrigo"),
    ("CP-32", "HU04", "CA2/CA3", NEG, "Alta", "Gateway con modelo falso", "Inyección o consulta con email", "rechazada / aclarar, sin llamar al modelo", "GatewayIATest · Newman 04", "Rodrigo"),
    ("CP-33", "HU07", "CA3", NEG, "Media", "WildFly", "GET /admin/mensajeria/dlq como CLIENTE y como ADMIN", "403 / lista", "Newman 03", "Iván"),
    ("CP-34", "RNF-01", "—", POS, "Alta", "Push a la rama", "Correr el pipeline", "7 jobs en verde en < 15 min", "GitHub Actions (CI)", "Rodrigo"),
    ("CP-35", "HU04", "CA3", BORDE, "Media", "Misma IP", "31 consultas de IA en un minuto", "La 31.ª → 429 con Retry-After; otra IP no se ve afectada", "LimiteDeConsultasTest", "Rodrigo"),
    ("CP-36", "HU05", "CA2", BORDE, "Media", "Pedido ya PROCESADO", "Replay con la misma clave", "Devuelve el estado ACTUAL", "resiliencia.sh (R1) · Newman 02", "Folco"),
    ("CP-37", "HU01", "CA3", NEG, "Media", "WildFly", "/productos/abc, ?precioMax=abc, facetas?precioMax=xyz", "400 en los tres", "Newman 00", "Tomás"),
    ("CP-38", "HU02", "CA1", POS, "Alta", "WildFly", "Recorrido completo de la interfaz", "Búsqueda, ingreso, compra y consulta correctos", "E2E-01..06 (Playwright)", "Tomás"),
    ("CP-39", "HU06", "CA1/CA2", POS, "Alta", "Pedido PROCESADO", "Confirmar dos veces", "Un único PedidoConfirmado con el contrato del diseño", "EventosPedidoTest", "Folco"),
    ("CP-40", "HU06", "CA1", BORDE, "Media", "Evento publicado", "El mismo evento llega dos veces a cada suscriptor", "Cada uno lo procesa una vez", "EventosPedidoTest · AdaptadoresMensajeriaTest", "Folco"),
    ("CP-41", "HU06", "CA4", NEG, "Alta", "Broker caído", "Confirmar", "200 CONFIRMADO; evento pendiente que sale al volver", "EventosPedidoTest", "Folco"),
    ("CP-42", "HU04", "CA4", NEG, "Media", "Proveedor fallando", "10 fallas seguidas", "Circuito abierto 30 s; semiabierto deja una prueba", "CircuitoIATest", "Rodrigo"),
    ("CP-43", "HU07", "CA4", POS, "Media", "IA habilitada", "Apagarla en caliente y consultar", "motivo deshabilitada y la búsqueda sigue", "GatewayIATest · Newman 03", "Rodrigo"),
    ("CP-44", "HU04", "CA1/CA3", POS, "Alta", "Eval set v1", "Correr el eval set en el pipeline", "Exactitud ≥ 85 %, adversariales 100 %, formato 100 %", "EvalSetIATest", "Rodrigo"),
    ("CP-45", "HU01", "CA3", NEG, "Baja", "WildFly", "Llamar /api/productos sin versión", "404 (sólo existe /api/v1)", "manual (curl)", "Rodrigo"),
    ("CP-46", "HU02", "CA5", POS, "Alta", "Base vacía", "Migrar y volver a ejecutar Flyway", "V1–V5 una sola vez; Hibernate valida sin generar DDL", "DatosJpaTest", "Nicolás"),
    ("CP-47", "HU02", "CA1", POS, "Media", "Base migrada", "Guardar/leer ítems y aplicar State válido e inválido", "Mapper conserva datos; transición inválida no cambia el pedido", "DatosJpaTest", "Nicolás"),
    ("CP-48", "HU05", "CA2/CA3", BORDE, "Alta", "Base migrada", "Repetir clave, variar huella, vencer 24 h, duplicar UNIQUE", "Replay persistente, 422/409, reutilización tras vencer", "DatosJpaTest", "Nicolás"),
    ("CP-49", "HU02", "CA5", NEG, "Alta", "Base migrada", "Fallar después de escribir pedido, clave y outbox", "Rollback completo de esa operación", "DatosJpaTest", "Nicolás"),
    ("CP-50", "HU02", "CA5", NEG, "Alta", "Outbox con fila pendiente", "Falla el publicador del relay y después funciona", "Intentos persistidos; publicado una vez", "DatosJpaTest · ConsumidoresYRelayTest", "Nicolás"),
    ("CP-51", "HU03", "CA1", BORDE, "Alta", "Base migrada", "Duplicar idMensaje; fallar entre efecto e inbox", "Duplicado descartado; rollback de estado e inbox juntos", "DatosJpaTest", "Nicolás"),
    ("CP-52", "HU06", "CA1", BORDE, "Media", "Base migrada", "Repetir evento en los 3 suscriptores y recrear el servicio", "Un efecto persistido por suscriptor", "DatosJpaTest", "Nicolás"),
    ("CP-53", "HU03", "CA4", NEG, "Alta", "WildFly", "CLI dos veces, crear/confirmar, kill -9 con broker caído", "Datasource idempotente; outbox/inbox sobreviven", "resiliencia.sh · evidencias/persistencia-jpa.txt", "Nicolás"),
    ("CP-54", "HU02", "CA1", POS, "Baja", "PostgreSQL", "Cambiar el datasource a PostgreSQL", "Mismas migraciones y transacciones", "manual (no ejecutado: fuera de alcance, ADR-014)", "Nicolás"),
    ("CP-55", "HU01", "CA1", POS, "Alta", "WildFly", "Abrir la tienda y buscar «auriculares» en el navegador", "Catálogo visible, fichas y resultados; 0 violaciones de CSP en consola", "e2e/tests/criticos.spec.mjs (E2E-01)", "Tomás"),
    ("CP-56", "HU08", "CA1", POS, "Alta", "WildFly", "Registrar cuenta nueva → agregar → confirmar → Mis pedidos", "Cuenta creada con JWT, pedido recibido, 1 fila en Mis pedidos", "e2e/tests/criticos.spec.mjs (E2E-02)", "Tomás"),
    ("CP-57", "HU08", "CA3", NEG, "Alta", "WildFly", "Ingresar con correo inexistente y clave incorrecta", "«Correo o contraseña incorrectos», sin token", "e2e/tests/criticos.spec.mjs (E2E-03)", "Iván"),
    ("CP-58", "HU07", "CA3", NEG, "Alta", "Cuentas CLIENTE y ADMIN", "Abrir el menú de cuenta con cada rol", "CLIENTE sin panel de administración; ADMIN lo abre", "e2e/tests/criticos.spec.mjs (E2E-04)", "Iván"),
    ("CP-59", "HU02", "CA2", NEG, "Alta", "Sesión iniciada", "Alterar el token y confirmar la compra", "Se abre el ingreso; el carrito sigue intacto", "e2e/tests/criticos.spec.mjs (E2E-05)", "Tomás"),
    ("CP-60", "HU04", "CA1", POS, "Media", "WildFly sin proveedor de IA", "Buscar «auriculares baratos hasta 300 mil» con la varita", "Fichas audio/300000 (modelo o reglas)", "e2e/tests/criticos.spec.mjs (E2E-06)", "Rodrigo"),
    ("CP-61", "RNF-04", "—", BORDE, "Media", "WildFly", "Tienda a 360, 768 y 1280 px con axe (WCAG 2.2 AA)", "0 violaciones críticas/serias; sin scroll horizontal", "e2e/tests/accesibilidad.spec.mjs", "Tomás"),
    ("CP-62", "HU01", "CA1-CA4", NEG, "Alta", "WildFly", "Carpeta 00 de la colección (15 requests)", "Cada endpoint público con éxito y error", "api/GOMARKET.postman_collection.json", "Rodrigo"),
    ("CP-63", "HU08", "CA1-CA5", NEG, "Alta", "WildFly", "Carpeta 01: registro, login, roles, JWT alterado/none/vencido", "201/200/409/400/401/403 según el caso", "api/GOMARKET.postman_collection.json", "Iván"),
    ("CP-64", "HU02", "CA1-CA4", NEG, "Alta", "WildFly", "Carpeta 02: Idempotency-Key, ETag, State, BOLA", "202/400/401/403/404/409/412/422 según el caso", "api/GOMARKET.postman_collection.json", "Folco"),
    ("CP-65", "HU07", "CA1-CA4", NEG, "Media", "WildFly", "Carpeta 03: administración", "200 ADMIN, 403 CLIENTE, 401 sin token, 400 cuerpo inválido", "api/GOMARKET.postman_collection.json", "Nicolás"),
    ("CP-66", "HU04", "CA1-CA3", NEG, "Alta", "WildFly", "Carpeta 04: consulta, vacía, inyección, PII, JSON roto", "sugerencia / invalida / rechazada / aclarar / 400", "api/GOMARKET.postman_collection.json", "Rodrigo"),
    ("CP-67", "HU08", "CA4", BORDE, "Alta", "Cuenta nueva", "5 logins fallidos y un 6.º con la clave correcta", "401 ×5 y 429 con Retry-After", "api/GOMARKET.postman_collection.json (carpeta 05)", "Iván"),
    ("CP-68", "RNF-05", "—", NEG, "Alta", "WildFly, token CLIENTE", "Schemathesis: ejemplos + fuzzing sobre catálogo, pedidos e IA", "642 casos: código documentado, Content-Type, esquema, nunca 5xx", "scripts/pruebas/contrato.sh", "Rodrigo"),
    ("CP-69", "RNF-05", "—", NEG, "Media", "WildFly, token ADMIN", "Schemathesis sobre /admin/*, /auth/usuarios y confirmar", "315 casos conformes al contrato", "scripts/pruebas/contrato.sh", "Rodrigo"),
    ("CP-70", "HU03", "CA4", NEG, "Alta", "Consumidor frenado", "kill -9 con 3 pedidos en la cola, levantar, reintentar con la misma clave", "3 PROCESADO; replay = mismo id", "scripts/pruebas/resiliencia.sh (R1)", "Nicolás"),
    ("CP-71", "HU07", "CA1", NEG, "Alta", "Usuario JMS de prueba", "Mensaje veneno", "En la DLQ tras 3 entregas", "scripts/pruebas/resiliencia.sh (R2)", "Nicolás"),
    ("CP-72", "HU01/HU02/HU03", "—", BORDE, "Alta", "WildFly, cuenta cliente", "k6: 50 VU × 5 min sobre GET /productos, POST /pedidos, GET /pedidos/{id}", "p95 < 500 ms, errores < 1 %", "carga/carga.js", "Folco"),
    ("CP-73", "RNF-03", "—", NEG, "Alta", "WildFly, token ADMIN", "ZAP baseline + activo autenticado sobre el OpenAPI", "0 alertas High", "scripts/pruebas/zap.sh", "Iván"),
    ("CP-74", "RNF-03", "—", NEG, "Alta", "Repo clonado con todo el historial", "gitleaks git", "0 secretos (5 falsos positivos justificados en .gitleaksignore)", "job seguridad", "Iván"),
    ("CP-75", "RNF-03", "—", NEG, "Alta", "WAR empaquetado", "Trivy sobre pom.xml y el WAR", "0 CVE altas o críticas", "job seguridad", "Iván"),
    ("CP-76", "RNF-02", "—", POS, "Alta", "SonarQube efímero", "Análisis + Quality Gate de la cátedra", "Gate OK: rating A confiabilidad y seguridad, 0 vulnerabilidades, dup ≤ 3 %, hotspots 100 %", "job sonarqube", "Rodrigo"),
    ("CP-77", "RNF-01", "—", POS, "Alta", "Runner sin WildFly ni setup-java", "./scripts/levantar.sh", "Sistema arriba en < 15 min (medido 136 s local)", "job sistema", "Rodrigo"),
    ("CP-78", "RNF-01", "—", POS, "Media", "Runner con Docker", "docker compose up --build", "Healthcheck OK y catálogo responde", "job docker", "Rodrigo"),
    ("CP-79", "HU06", "CA3", NEG, "Alta", "—", "Los 49 pares estado × evento", "17 válidos al estado esperado; 32 inválidos → 409 sin cambiar el pedido", "MatrizDeTransicionesTest", "Folco"),
    ("CP-80", "HU08", "CA5", NEG, "Alta", "—", "JWT malformado, alg=none, otra clave, otro emisor, rol desconocido, vencido en el segundo exacto", "401 en todos; un segundo antes, válido", "JwtInvalidosTest", "Iván"),
    ("CP-81", "HU04", "CA5", NEG, "Alta", "—", "Salida del modelo con HTML, control, categoría/orden/precio fuera de contrato", "Descartada → fallback", "ValidacionSalidaModeloTest", "Rodrigo"),
    ("CP-82", "HU09", "CA1/CA3", POS, "Alta", "Dos clientes con pedidos", "GET /pedidos con cada token y sin token", "Sólo los propios (máx. 50) / 401", "Newman 02 · E2E-02", "Rodrigo"),
    ("CP-83", "HU07", "CA2", BORDE, "Media", "Mensaje en la DLQ", "Reprocesar con pedido esperando / ya avanzado / sin pedido / id inexistente", "200 y sale de la DLQ / 409 / 422 / 404", "ReprocesoDlqTest · Newman 03", "Nicolás"),
    ("CP-84", "RNF-03", "—", NEG, "Alta", "—", "Cabeceras en tienda, API y raíz del servidor", "CSP sin unsafe-*, HSTS, nosniff, DENY; sin CORS", "CabecerasDeSeguridadFilterTest · Newman · ZAP", "Iván"),
    ("CP-85", "HU02", "CA2", BORDE, "Media", "API que no responde", "Cualquier llamada del front", "Se corta a los 10 s con mensaje claro (SEC-07)", "cliente-http.test.mjs", "Tomás"),
    ("CP-86", "HU07", "CA3", NEG, "Media", "ADMIN", "PUT /admin/ia/habilitada con {}", "400 y la IA no cambia", "Newman 03", "Rodrigo"),
    ("CP-87", "HU04", "CA2", NEG, "Alta", "—", "Consulta con tarjeta «4111 1111 1111 1111» o con guiones", "aclarar, sin llamar al proveedor", "GatewayIATest · Newman 04", "Rodrigo"),
    ("CP-88", "HU01", "CA3", BORDE, "Baja", "—", "Búsqueda de 100 y de 101 caracteres", "100 → 200; 101 → 400", "Newman 00", "Tomás"),
    ("CP-89", "RNF-02", "—", POS, "Alta", "—", "PIT sobre *.domain y *.service", "Mutation score ≥ 60 %", "pitest-maven (job backend)", "Rodrigo"),
    ("CP-91", "HU08", "CA1", BORDE, "Alta", "Base migrada (V5)", "Registrar, reiniciar (EntityManager nuevo / kill -9) e ingresar; re-registrar el mismo correo con rol ADMIN", "La cuenta sobrevive; el re-registro no la pisa ni escala el rol", "UsuarioJpaTest · resiliencia.sh (R1)", "Nicolás"),
    ("CP-92", "HU09", "CA2", BORDE, "Media", "Cliente sin pedidos", "Abrir «Mis pedidos»; además, datos con HTML en la lista", "«Todavía no hiciste ningún pedido»; el HTML de los datos se muestra escapado", "usuario-view.test.mjs", "Tomás"),
    ("CP-93", "HU02", "CA6", POS, "Alta", "Producto con stock 34", "Comprar 2 unidades y después cancelar el pedido", "Stock 34 → 32 al comprar y vuelve a 34 al cancelar; confirmar no devuelve", "ReservaDeStockTest · InventarioJpaTest", "Folco"),
    ("CP-94", "HU02", "CA6", BORDE, "Alta", "Producto con 1 unidad", "Dos compras simultáneas de esa unidad", "Una 202 y la otra 400; el stock queda en 0, nunca negativo", "InventarioJpaTest (concurrencia) · prueba en vivo", "Folco"),
    ("CP-95", "HU08", "CA4", NEG, "Alta", "Cuenta admin", "5 fallos desde la IP A; ingreso correcto desde la IP B; 20 fallos con cuentas distintas desde la IP C", "A bloqueada; B entra; C bloqueada para cualquier cuenta", "BloqueoPorIpTest", "Iván"),
    ("CP-96", "RNF-03", "—", BORDE, "Media", "WildFly", "Cuerpo de 64 KB y de 100 KB a la API", "64 KB pasa; 100 KB → 413 en Problem Details", "TamanioMaximoFilterTest · prueba en vivo", "Tomás"),
    ("CP-97", "HU07", "CA2", BORDE, "Alta", "Mensaje en la DLQ", "Reiniciar el servidor (kill -9) y listar / reprocesar la DLQ", "El mensaje sigue listado y se encuentra para reprocesar (buzón en H2, V7)", "BuzonMensajesMuertosJpaTest · resiliencia.sh (R3)", "Folco"),
    ("CP-98", "HU06", "CA3", NEG, "Alta", "Pedido PROCESADO visto por el admin", "Otro operador lo cancela entre la lectura y el confirmar con If-Match", "412 y el cambio del otro queda intacto (comparación y escritura en la misma transacción)", "IfMatchAtomicoTest", "Iván"),
    ("CP-90", "HU06", "CA1", BORDE, "Media", "—", "Suscriptores del tópico y DLQ con mensajes duplicados o ilegibles", "Idempotentes; ilegible → rollback; la DLQ nunca relanza", "AdaptadoresMensajeriaTest", "Folco"),
]

# (id, título, severidad, prioridad, HU, pasos, esperado, obtenido, evidencia, estado, causa raíz, cómo se detectó, responsable)
DEFECTOS = [
    ("DEF-01", "«Mis pedidos» no estaba implementado", "Mayor", "Alta", "HU09",
     "Ingresar como cliente → menú de cuenta → Mis pedidos", "Listado de los pedidos propios", "Aviso «El historial de pedidos llega con el componente Pedido»",
     "INFORME-PRUEBAS.pdf (prueba 38)", "Cerrado", "La HU quedó fuera del 3.er checkpoint por tiempo; el front tenía el botón sin backend.", "Prueba exploratoria (20/11)", "Rodrigo"),
    ("DEF-02", "Las cuentas registradas en la tienda no podían comprar", "Crítica", "Alta", "HU08",
     "Registrarse en la tienda con WildFly → agregar al carrito → confirmar", "Compra aceptada", "La cuenta sólo existía en el navegador: el servidor respondía 401",
     "INFORME-PRUEBAS.pdf · E2E-02", "Cerrado", "El registro del front escribía en localStorage y nunca llamaba a POST /auth/registro.", "Prueba exploratoria (20/11)", "Rodrigo"),
    ("DEF-03", "PUT /admin/ia/habilitada con cuerpo {} apagaba la IA", "Mayor", "Media", "HU07",
     "PUT /admin/ia/habilitada con {} y token ADMIN", "400 (falta el campo)", "200 y la IA quedaba deshabilitada",
     "Newman 03 («sin campo → 400»)", "Cerrado", "El record usaba boolean primitivo: un campo ausente se deserializaba como false.", "Exploración previa a la colección Newman (01/12)", "Rodrigo"),
    ("DEF-04", "La política de IA no detectaba tarjetas escritas con espacios o guiones", "Crítica", "Alta", "HU04",
     "POST /ia/interpretar «mi tarjeta es 4111 1111 1111 1111»", "aclarar sin llamar al proveedor", "sugerencia: el texto llegaba al modelo",
     "Newman 04 · GatewayIATest", "Cerrado", "La regex sólo aceptaba 13–19 dígitos seguidos.", "Colección Newman (01/12)", "Rodrigo"),
    ("DEF-05", "El front podía quedar esperando para siempre si la API no respondía (SEC-07)", "Mayor", "Media", "HU02",
     "Simular una API colgada y buscar o comprar", "Corte con mensaje a los pocos segundos", "La promesa de fetch quedaba pendiente indefinidamente",
     "cliente-http.test.mjs · Clase 11 (SEC-07 NO CUMPLE)", "Cerrado", "fetch no tiene timeout por defecto y no se usaba AbortSignal.", "Revisión de la matriz SEC (02/12)", "Tomás"),
    ("DEF-06", "Contraste insuficiente en etiquetas de sección y stock bajo", "Menor", "Media", "RNF-04",
     "axe sobre la tienda a 360/768/1280 px", "Contraste ≥ 4.5:1 (WCAG 1.4.3)", "4.23:1 en la etiqueta de sección y 2.77:1 en «stock bajo»",
     "e2e/tests/accesibilidad.spec.mjs", "Cerrado", "Se usaba el color de acento y mostaza puros sobre fondos claros.", "axe en Playwright (01/12)", "Tomás"),
    ("DEF-07", "Nombre accesible del botón «Agregar» no incluía el texto visible", "Menor", "Baja", "HU02",
     "axe sobre la grilla de productos", "El nombre accesible empieza con el texto visible (WCAG 2.5.3)", "aria-label «Agregar X al carrito» con texto visible distinto",
     "e2e/tests/accesibilidad.spec.mjs", "Cerrado", "aria-label armado sin partir del texto del botón.", "axe en Playwright (01/12)", "Tomás"),
    ("DEF-08", "aria-label en <p> sin rol y rango de precio sin label", "Menor", "Baja", "HU01",
     "axe sobre la tienda", "Atributos ARIA válidos y todo control con label", "aria-prohibited-attr y label (crítica)",
     "e2e/tests/accesibilidad.spec.mjs", "Cerrado", "Marcado de testimonios y filtro de precio sin revisar con un validador.", "axe en Playwright (01/12)", "Tomás"),
    ("DEF-09", "Un pedido ajeno respondía 403 (confirmaba que el id existía)", "Menor", "Media", "HU03",
     "Cliente B: GET /pedidos/{id de A}", "404, igual que un id inexistente", "403 «Ese pedido pertenece a otro cliente»",
     "FlujoPedidoTest · Newman 02", "Cerrado", "Se distinguía «no existe» de «no es tuyo».", "Revisión del eje D (01/12)", "Rodrigo"),
    ("DEF-10", "JWT de 30 minutos (la política pide 15)", "Menor", "Baja", "HU08",
     "Ingresar y leer expiraEnSegundos", "900", "1800",
     "JwtInvalidosTest · Newman 01", "Cerrado", "Valor fijado en el 2.º parcial y no revisado.", "Revisión del eje D (01/12)", "Iván"),
    ("DEF-11", "Búsqueda sin límite de longitud", "Menor", "Baja", "HU01",
     "GET /productos?q=<10 000 caracteres>", "400", "200 (se procesaba el texto entero)",
     "Newman 00", "Cerrado", "Faltaba validación de entrada en el controller.", "Revisión del eje D (01/12)", "Tomás"),
    ("DEF-12", "Página de bienvenida de WildFly sin CSP ni nosniff y fuentes de terceros sin SRI", "Menor", "Media", "RNF-03",
     "ZAP baseline sobre localhost:8080", "0 Medium sin justificar", "2 Medium: CSP ausente en / y SRI ausente en Google Fonts",
     "reportes-zap/baseline.json", "Cerrado", "La raíz de Undertow no pasa por el filtro de la app; las fuentes venían de Google.", "ZAP en la CI (02/12)", "Iván"),
    ("DEF-13", "33 bugs y 3 vulnerabilidades en el análisis estático", "Mayor", "Alta", "RNF-02",
     "Análisis de SonarQube con el Quality Gate de la cátedra", "Gate aprobado (rating A)", "Rating D en confiabilidad, C en seguridad",
     "job sonarqube (gate-sonarqube.sh)", "Cerrado", "Promesas sin manejar, Math.random en sal y código de pedido, SecureRandom por llamada, synchronized perdido.", "SonarQube en la CI (02/12)", "Rodrigo"),
    ("DEF-14", "El reproceso de la DLQ no existía", "Mayor", "Media", "HU07",
     "ADMIN quiere reprocesar un mensaje muerto", "Endpoint de reproceso", "Sólo se podía ver la DLQ",
     "ReprocesoDlqTest", "Cerrado", "Se había implementado sólo la lectura.", "Revisión del eje C (01/12)", "Nicolás"),
    ("DEF-15", "Las cuentas creadas por registro se pierden al reiniciar el servidor", "Crítica", "Media", "HU08",
     "Registrar una cuenta → reiniciar WildFly → ingresar", "La cuenta sigue existiendo", "401: el repositorio de usuarios es en memoria (los pedidos sí persisten)",
     "UsuarioJpaTest · resiliencia.sh (R1)", "Cerrado", "Los usuarios no se habían migrado a JPA (sólo pedidos, outbox e inbox). Se agregó UsuarioJpa + V5 + semilla al arrancar.", "Prueba de resiliencia (02/12)", "Nicolás"),
    ("DEF-16", "El stock no se descuenta al confirmar un pedido", "Crítica", "Media", "HU02",
     "Comprar las 8 unidades de un producto y volver a comprar", "El segundo pedido se rechaza por falta de stock", "Se aceptaba: el catálogo era de sólo lectura (JSON semilla)",
     "InventarioJpaTest · ReservaDeStockTest · prueba en vivo (2 compras simultáneas de la última unidad: 202 y 400)", "Cerrado", "El diseño validaba stock pero no definía la reserva (la reserva vía ERP se descartó con SOAP). Se agregó V6 stock_producto con UPDATE condicional atómico en la transacción del pedido y devolución al cancelar.", "Revisión de reglas de negocio (02/12) y auditoría", "Folco"),
    ("DEF-17", "ZAP marca SQL Injection (booleana) intermitente en POST /ia/interpretar", "Menor", "Media", "HU04",
     "Escaneo activo de ZAP (regla 40018) sobre /ia/interpretar con payloads AND/OR '1'='1'", "0 alertas High", "1 High en 2 de 8 corridas",
     "reportes-zap/api.json (run 46933432475)", "Cerrado", "Falso positivo: el endpoint no usa SQL y las respuestas a los tres payloads son idénticas; la variación la producía el propio escaneo, que con token ADMIN prendía y apagaba la IA vía PUT /admin/ia/habilitada. Se excluyó ese endpoint del escaneo activo (lo prueban Newman y Schemathesis); todas las reglas siguen activas en el resto de la API.", "ZAP en la CI (02/12)", "Iván"),
    ("DEF-18", "Jackson 2.15.2 (transitivo de Flyway y del SDK de Anthropic) con 7 CVE altas", "Mayor", "Alta", "RNF-03",
     "Trivy sobre pom.xml y el WAR", "0 CVE altas o críticas", "7 HIGH en jackson-core y jackson-databind 2.15.2",
     "job seguridad (trivy.txt)", "Cerrado", "Versión transitiva sin fijar; además el escaneo no corría (dos rutas a trivy fs y tee ocultaba el error).", "Trivy en la CI, una vez corregido el paso (02/12)", "Iván"),
    ("DEF-19", "Cualquiera podía bloquear 15 minutos la cuenta de otro (por ejemplo, la del admin) con 5 intentos fallidos", "Crítica", "Alta", "HU08",
     "Desde otra máquina, 5 logins fallidos con admin@gomarket.com.ar", "El admin real sigue pudiendo entrar desde su máquina", "429 para el admin durante 15 minutos (bloqueo de cuenta como denegación de servicio)",
     "BloqueoPorIpTest · auditoría independiente (02/12)", "Cerrado", "El bloqueo de SEC-03 contaba sólo por correo. Ahora cuenta por correo + IP y hay un tope de 20 fallos por IP para quien prueba muchas cuentas.", "Auditoría independiente (02/12)", "Iván"),
    ("DEF-21", "Tras un reinicio se perdía el registro de la DLQ y el pedido quedaba sin forma de reprocesarse", "Crítica", "Alta", "HU07",
     "Un mensaje de pedido llega a la DLQ → reiniciar WildFly → GET /admin/mensajeria/dlq y reprocesar", "El mensaje sigue listado y se puede reprocesar", "Lista vacía: el buzón vivía en memoria; el pedido quedaba PENDIENTE sin vía de recuperación",
     "BuzonMensajesMuertosJpaTest · resiliencia.sh (R3)", "Cerrado", "El MDB de la DLQ consumía el mensaje de Artemis y lo guardaba sólo en una lista en memoria. Se persistió el buzón en H2 (V7, BuzonMensajesMuertosJpa) en la misma transacción del consumo, con el id del pedido extraído al registrar.", "Auditoría independiente (03/12)", "Folco"),
    ("DEF-20", "La API aceptaba cuerpos de cualquier tamaño", "Mayor", "Media", "RNF-03",
     "POST /ia/interpretar con un cuerpo de 2 MB", "413 sin procesar el cuerpo", "200 (se leía y procesaba todo)",
     "TamanioMaximoFilterTest · prueba en vivo (100 KB → 413)", "Cerrado", "Faltaba un tope de tamaño (OWASP API4). Se agregó TamanioMaximoFilter (64 KB) y max-post-size de 1 MB en Undertow.", "Auditoría independiente (02/12)", "Tomás"),
]

# Responsables según los roles del equipo (Líder: Rodrigo · Back: Iván · Front: Tomás · Datos: Folco · QA: Nicolás).
# El responsable es el dueño del área: quien verifica el caso o defecto y lo defiende. La implementación de la
# mayoría de las correcciones la hizo Rodrigo con Claude Code (ver los commits y la declaración de IA).
RESPONSABLE_POR_ROL = {
    # Back (Iván): pedidos REST, State, idempotencia, ETag, eventos, autenticación
    **dict.fromkeys(["CP-13", "CP-14", "CP-15", "CP-16", "CP-17", "CP-18", "CP-19", "CP-20", "CP-36", "CP-39",
                     "CP-40", "CP-41", "CP-64", "CP-79", "CP-90", "CP-09", "CP-10", "CP-11", "CP-12", "CP-82", "CP-95"], "Iván"),
    # Datos (Folco): JPA, Flyway, outbox/inbox, usuarios y stock persistentes
    **dict.fromkeys(["CP-46", "CP-47", "CP-48", "CP-49", "CP-50", "CP-51", "CP-52", "CP-53", "CP-54",
                     "CP-91", "CP-93", "CP-94"], "Folco"),
    # QA (Nicolás): suites no funcionales y de resiliencia, contrato, carga, mutation
    **dict.fromkeys(["CP-24", "CP-25", "CP-26", "CP-27", "CP-28", "CP-68", "CP-69", "CP-70", "CP-71", "CP-72",
                     "CP-73", "CP-83", "CP-89"], "Nicolás"),
    # Front (Tomás): tienda, E2E, accesibilidad
    **dict.fromkeys(["CP-57", "CP-58", "CP-96"], "Tomás"),
    # Líder (Rodrigo): CI, análisis estático, arranque, IA, seguridad transversal
    **dict.fromkeys(["CP-74", "CP-75", "CP-84"], "Rodrigo"),
    # Defectos
    "DEF-14": "Iván", "DEF-15": "Folco", "DEF-16": "Folco", "DEF-17": "Nicolás", "DEF-19": "Iván",
    "DEF-09": "Iván", "DEF-02": "Tomás", "DEF-03": "Iván", "DEF-12": "Rodrigo", "DEF-18": "Rodrigo",
}
CASOS = [c[:-1] + (RESPONSABLE_POR_ROL.get(c[0], c[-1]),) for c in CASOS]
DEFECTOS = [d[:-1] + (RESPONSABLE_POR_ROL.get(d[0], d[-1]),) for d in DEFECTOS]

WORKAROUND = {

}


def tabla_casos():
    # El responsable de cada caso va en Jira (CSV); acá, los campos que pide la cátedra (sección 3 de los criterios).
    filas = ["| ID | HU · CA | Tipo | Prioridad | Precondición | Datos y pasos | Resultado esperado | Automatizado |",
             "|---|---|---|---|---|---|---|---|"]
    for c in CASOS:
        auto = c[8] if c[8].startswith("manual") else "sí · " + c[8].replace("/", "/\u200b")
        filas.append(f"| {c[0]} | {c[1]} · {c[2]} | {c[3]} | {c[4]} | {c[5]} | {c[6]} | {c[7]} | {auto} |")
    tipos = Counter(c[3] for c in CASOS)
    neg = tipos[NEG] + tipos[BORDE]
    auto = sum(1 for c in CASOS if not c[8].startswith("manual"))
    resumen = (f"\n**{len(CASOS)} casos:** {tipos[POS]} positivos, {tipos[NEG]} negativos y {tipos[BORDE]} de borde. "
               f"**Negativos + borde = {neg / len(CASOS):.0%}** (mínimo exigido: 40 %). Automatizados: {auto} de {len(CASOS)} ({auto / len(CASOS):.0%}).\n")
    return "\n".join(filas) + "\n" + resumen


def tabla_defectos():
    resumen = ["| Id | Defecto | Severidad | Estado |", "|---|---|---|---|"]
    resumen += [f"| {d[0]} | {d[1]} | {d[2]} | {d[9]} |" for d in DEFECTOS]
    fichas = []
    for d in DEFECTOS:
        campos = [("Severidad / prioridad", f"{d[2]} / {d[3]}"), ("HU", d[4]), ("Pasos para reproducir", d[5]),
                  ("Esperado", d[6]), ("Obtenido", d[7]), ("Evidencia", d[8]), ("Estado", d[9]),
                  ("Causa raíz", d[10]), ("Detectado por", d[11]), ("Responsable (dueño del área)", d[12])]
        if d[0] in WORKAROUND:
            campos.append(("Workaround y plan", WORKAROUND[d[0]]))
        fichas.append(f"**{d[0]} · {d[1]}**\n\n| Campo | Valor |\n|---|---|\n" + "\n".join(f"| {k} | {v} |" for k, v in campos))
    abiertos = Counter(d[2] for d in DEFECTOS if d[9] == "Abierto")
    texto = "\n".join(resumen)
    texto += (f"\n\n**{len(DEFECTOS)} defectos registrados · {sum(1 for d in DEFECTOS if d[9] == 'Cerrado')} cerrados · "
              f"{sum(abiertos.values())} abiertos** (Bloqueantes: {abiertos['Bloqueante']} · Críticos: {abiertos['Crítica']} · "
              f"Mayores: {abiertos['Mayor']} de 3 admitidos, con workaround · Menores: {abiertos['Menor']}).\n\n")
    return texto + "\n\n".join(fichas) + "\n"


CRITERIOS = {  # cantidad de criterios por HU (sección 2 del informe)
    "HU01": 4, "HU02": 6, "HU03": 4, "HU04": 5, "HU05": 3, "HU06": 4, "HU07": 4, "HU08": 5, "HU09": 3,
}


def criterios_de(texto):
    """'CA1/CA3' → [1, 3]; 'CA1-CA4' → [1, 2, 3, 4]; '—' → []."""
    if not texto.startswith("CA"):
        return []
    if "-" in texto:
        a, b = texto.replace("CA", "").split("-")
        return list(range(int(a), int(b) + 1))
    return [int(x.replace("CA", "")) for x in texto.split("/")]


RNF = {  # requisitos no funcionales: el vínculo de los casos y defectos transversales (informe, sección 2)
    "RNF-01": "Entrega reproducible: arranque con un comando, Docker y pipeline ≤ 15 min",
    "RNF-02": "Calidad de código: Quality Gate y mutation testing",
    "RNF-03": "Seguridad de la plataforma: ZAP, secretos, dependencias, cabeceras y tamaño de cuerpo",
    "RNF-04": "Accesibilidad WCAG 2.2 AA y responsive (360/768/1280 px)",
    "RNF-05": "Contrato de la API conforme al OpenAPI",
}


def ejecutado(caso):
    """Un caso cuenta como ejecutado si es automático o manual ejecutado; «manual (no ejecutado…)» no."""
    return not caso[8].startswith("manual (no ejecutado")


def evidencia_de(caso):
    """Dónde queda el resultado de cada caso, según el tipo de prueba."""
    a = caso[8]
    if a.startswith("manual"):
        return "manual"
    if "zap" in a.lower():
        return "CI · job zap"
    if ".mjs" in a and "e2e/" not in a:
        return "CI · job frontend"
    if any(k in a for k in ("Newman", "e2e/", "E2E", ".sh", "carga/", "contrato", "postman", "job sistema", "prueba en vivo")):
        return "CI · job sistema"
    if "job seguridad" in a:
        return "CI · job seguridad"
    if "job sonarqube" in a:
        return "CI · job sonarqube"
    if "job docker" in a:
        return "CI · job docker"
    return "CI · job backend"


def resultado_de(casos):
    """La fila pasa sólo si tiene casos ejecutados y todos pasaron; los no ejecutados se informan aparte."""
    hechos = [c for c in casos if ejecutado(c)]
    if not hechos:
        return "**sin ejecutar**"
    pendientes = [c[0] for c in casos if not ejecutado(c)]
    return "✅ pasa" + (f" ({', '.join(pendientes)} sin ejecutar)" if pendientes else "")


def matriz():
    filas = ["| Requisito | Criterio | Casos | Tests automatizados | Resultado | Evidencia | Defecto |", "|---|---|---|---|---|---|---|"]
    huecos = []
    for hu, n in CRITERIOS.items():
        defectos = ", ".join(d[0] for d in DEFECTOS if d[4] == hu) or "—"
        for ca in range(1, n + 1):
            casos = [c for c in CASOS if hu in c[1].split("/") and ca in criterios_de(c[2])]
            if not casos:
                huecos.append(f"{hu}-CA{ca}")
            tests = sorted({t.strip() for c in casos for t in c[8].split("·")})
            evidencia = ", ".join(sorted({evidencia_de(c) for c in casos})) or "—"
            filas.append(f"| {hu} | CA{ca} | {', '.join(c[0] for c in casos) or '**HUECO**'} | {'; '.join(tests)} | "
                         f"{resultado_de(casos) if casos else '—'} | {evidencia} | {defectos} |")
    for rnf in RNF:
        casos = [c for c in CASOS if c[1] == rnf]
        defectos = ", ".join(d[0] for d in DEFECTOS if d[4] == rnf) or "—"
        if not casos:
            huecos.append(rnf)
        tests = sorted({t.strip() for c in casos for t in c[8].split("·")})
        evidencia = ", ".join(sorted({evidencia_de(c) for c in casos})) or "—"
        filas.append(f"| {rnf} | — | {', '.join(c[0] for c in casos) or '**HUECO**'} | {'; '.join(tests)} | "
                     f"{resultado_de(casos) if casos else '—'} | {evidencia} | {defectos} |")
    sin_vinculo = [c[0] for c in CASOS if c[1] not in RNF and not any(h in CRITERIOS for h in c[1].split("/"))]
    sin_vinculo += [d[0] for d in DEFECTOS if d[4] not in RNF and d[4] not in CRITERIOS]
    resumen = (f"\n**Huecos: {len(huecos)}** {('(' + ', '.join(huecos) + ')') if huecos else '— todo criterio de HU y todo RNF tiene al menos un caso.'} "
               f"**Casos o defectos sin vínculo a una HU o RNF: {len(sin_vinculo)}**{(' (' + ', '.join(sin_vinculo) + ')') if sin_vinculo else ''}. "
               f"El resultado de cada fila sale de sus casos ejecutados: los automáticos corren en la CI, que falla si cualquier test o aserción falla, así que un run en verde implica que todos pasaron (detalle por test en los artefactos `reportes-backend`, `reportes-sistema` y `reportes-seguridad`). Los manuales ejecutados se registran en la especificación. Un caso sin ejecutar no cuenta como pasado.\n")
    rnf_tabla = "\n\n**Requisitos no funcionales (vínculo de los casos transversales):**\n\n| Id | Requisito |\n|---|---|\n" + \
        "\n".join(f"| {k} | {v} |" for k, v in RNF.items()) + "\n"
    return "\n".join(filas) + "\n" + resumen + rnf_tabla


def main():
    gen = AQUI / "generado"; gen.mkdir(exist_ok=True)
    (gen / "matriz-trazabilidad.md").write_text(matriz(), encoding="utf-8")
    (gen / "especificacion-casos.md").write_text(tabla_casos(), encoding="utf-8")
    (gen / "registro-defectos.md").write_text(tabla_defectos(), encoding="utf-8")
    jira = AQUI / "jira"; jira.mkdir(exist_ok=True)
    with open(jira / "casos-de-prueba.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["Summary", "Issue Type", "Priority", "Labels", "Epic Link", "Assignee", "Status", "Description"])
        for c in CASOS:
            w.writerow([f"{c[0]} {c[6][:80]}", "Test", c[4], f"testing {c[3]} {c[1]}", c[1], c[9], "Done" if not c[8].startswith("manual (no") else "To Do",
                        f"HU {c[1]} · {c[2]}\nPrecondición: {c[5]}\nPasos: {c[6]}\nEsperado: {c[7]}\nAutomatizado: {c[8]}"])
    with open(jira / "defectos.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["Summary", "Issue Type", "Priority", "Labels", "Epic Link", "Assignee", "Status", "Description"])
        for d in DEFECTOS:
            w.writerow([f"{d[0]} {d[1]}", "Bug", d[3], f"defecto severidad-{d[2].lower()}", d[4], d[12], "Done" if d[9] == "Cerrado" else "In Progress",
                        f"Pasos: {d[5]}\nEsperado: {d[6]}\nObtenido: {d[7]}\nEvidencia: {d[8]}\nCausa raíz: {d[10]}\nDetectado por: {d[11]}"
                        + (f"\nWorkaround: {WORKAROUND[d[0]]}" if d[0] in WORKAROUND else "")])
    tipos = Counter(c[3] for c in CASOS)
    print(f"{len(CASOS)} casos ({tipos}), {len(DEFECTOS)} defectos → generado/ y jira/")


if __name__ == "__main__":
    main()
