| ID | HU · CA | Tipo | Prioridad | Precondición | Datos y pasos | Resultado esperado | Automatizado |
|---|---|---|---|---|---|---|---|
| CP-01 | HU01 · CA2 | positivo | Alta | Catálogo semilla | Buscar `cafe` (sin acento ni mayúscula) | Aparece «Cafetera» | sí · CatalogoServiceImplTest |
| CP-02 | HU01 · CA2 | borde | Media | Catálogo semilla | Buscar dos palabras que no están juntas en ningún producto | 0 resultados (exige todas las palabras) | sí · CatalogoServiceImplTest |
| CP-03 | HU01 · CA1 | positivo | Alta | Catálogo semilla | Filtrar audio + stock + precioMax 300000 (inclusivo) + precio-asc | Lista filtrada, tope inclusivo y orden no decreciente | sí · CatalogoServiceImplTest · Newman 00 |
| CP-04 | HU01 · CA1 | positivo | Media | Catálogo semilla | GET /productos/facetas con categoría elegida | Conteo de TODAS las categorías (la faceta ignora su propio filtro) | sí · CatalogoServiceImplTest |
| CP-05 | HU01 · CA3 | negativo | Media | WildFly | GET /productos/9999 | 404 en Problem Details | sí · ProblemasTest · Newman 00 |
| CP-06 | HU02 · CA3 | borde | Alta | Producto con stock 8 | Agregar al carrito la unidad 9 | Rechazado con motivo tope-stock | sí · carrito-service.test.mjs |
| CP-07 | HU08 · CA3/CA4 | negativo | Alta | Cuenta existente | Ingreso correcto / clave incorrecta / 5 fallos + 1 | 200 con JWT / 401 / 429 con Retry-After | sí · AuthServiceTest · AuthResourceTest · Newman 05 |
| CP-08 | HU07 · CA3 | negativo | Alta | WildFly | Endpoint protegido sin token / con rol insuficiente | 401 / 403 en Problem Details | sí · AutorizadorDeAccesoTest · Newman |
| CP-09 | HU03 · CA3 | negativo | Alta | Pedido de Ana | Otro cliente consulta y cancela el pedido de Ana | 404 en los dos (BOLA): nunca el dato | sí · FlujoPedidoTest · Newman 02 |
| CP-10 | HU02 · CA4 | negativo | Alta | Cliente autenticado | POST /pedidos con precio, total, estado y cliente en el cuerpo | Se ignoran: total del catálogo, dueño del token | sí · PedidoServiceTest · Newman 02 |
| CP-11 | HU02 · CA3 | borde | Alta | Cliente autenticado | Pedido con 0 ítems, 50 y 51 ítems, ítem repetido o nulo, cantidad 0 o negativa, sin stock | 50 ítems → OK; el resto → 400 | sí · PedidoServiceTest · LimitesDelPedidoTest |
| CP-12 | HU02 · CA1 | positivo | Alta | WildFly + Artemis | Crear pedido → cola → MDB | PENDIENTE → PROCESADO | sí · FlujoPedidoTest · E2E-02 |
| CP-13 | HU06 · CA3 | negativo | Alta | Pedido CONFIRMADO / PENDIENTE | Cancelar el confirmado; confirmar el pendiente | 409 en Problem Details | sí · PedidoStateTest · MatrizDeTransicionesTest · Newman 02 |
| CP-14 | HU05 · CA3 | negativo | Alta | Cliente autenticado | POST /pedidos sin Idempotency-Key | 400 | sí · IdempotenciaPedidosTest · Newman 02 |
| CP-15 | HU05 · CA1 | positivo | Alta | Pedido aceptado con clave K | Reenviar mismo cuerpo con K | 202, mismo id, Idempotent-Replayed: true, sin pedido nuevo | sí · IdempotenciaPedidosTest · Newman 02 |
| CP-16 | HU05 · CA3 | negativo | Alta | Pedido aceptado con clave K | Reusar K con otro cuerpo | 422 | sí · IdempotenciaPedidosTest · Newman 02 |
| CP-17 | HU05 · CA3 | borde | Media | Primera operación en curso | Segunda llamada con la misma K | 409 con Retry-After | sí · IdempotenciaPedidosTest |
| CP-18 | HU05 · CA3 | borde | Media | Broker caído en el primer intento | Reintentar con la misma K | Se procesa (la clave se liberó) | sí · IdempotenciaPedidosTest |
| CP-19 | HU03 · CA2 | positivo | Media | Pedido con ETag E | GET con If-None-Match: E | 304 sin cuerpo | sí · EtagsTest · Newman 02 |
| CP-20 | HU06 · CA3 | negativo | Alta | Pedido consultado con ETag E y modificado después | Confirmar con If-Match viejo | 412, el pedido no cambia | sí · Newman 02 |
| CP-21 | HU01 · CA3 | negativo | Media | WildFly | Ruta inexistente / método no permitido / Content-Type incorrecto | 404 / 405 / 415 en application/problem+json | sí · Newman 00 · Schemathesis |
| CP-22 | HU08 · CA3 | negativo | Media | WildFly | JSON mal formado en registro e IA | 400 en Problem Details | sí · CuerpoInvalidoMapperTest · Newman |
| CP-23 | HU02 · CA3 | negativo | Media | Excepción no controlada | Provocar error inesperado | 500 genérico, sin stack trace ni clases internas | sí · ProblemasTest · Newman (regex) |
| CP-24 | HU03 · CA1 | borde | Alta | Mensaje ya procesado | Entregar dos veces el mismo idMensaje | El segundo se ignora (consumidor idempotente) | sí · FlujoPedidoTest · RegistroDeMensajesTest |
| CP-25 | HU06 · CA2 | borde | Media | Pedido CONFIRMADO | Reentrega tardía del mensaje | Sigue CONFIRMADO | sí · FlujoPedidoTest · MatrizDeTransicionesTest |
| CP-26 | HU07 · CA1 | negativo | Alta | WildFly con usuario JMS de prueba | Mandar un mensaje inválido a ProcesarPedidoQueue | 3 entregas fallidas → ProcesarPedidoDLQ y visible en /admin/mensajeria/dlq | sí · scripts/​pruebas/​resiliencia.sh (R2) |
| CP-27 | HU02 · CA5 | negativo | Alta | Publicador que falla | Crear pedido con el broker caído | 202; outbox pendiente; al volver se publica y procesa | sí · DatosJpaTest · ConsumidoresYRelayTest |
| CP-28 | HU03 · CA4 | negativo | Alta | Consumidor frenado, 3 pedidos en cola | kill -9 de WildFly (broker embebido) y volver a levantar | Los 3 llegan a PROCESADO solos | sí · scripts/​pruebas/​resiliencia.sh (R1) |
| CP-29 | HU04 · CA4 | negativo | Alta | Modelo que tarda más que el presupuesto | Consulta de IA | Corta a los 5 s, fallback con motivo timeout | sí · GatewayIATest |
| CP-30 | HU04 · CA4 | negativo | Alta | Proveedor caído / sin credenciales / saturado | Consulta de IA | Fallback (error, sin-proveedor, saturado) y el cupo vuelve | sí · GatewayIATest |
| CP-31 | HU04 · CA1 | positivo | Media | Sin proveedor (reglas) | «auriculares baratos hasta 50 mil» | audio, precio-asc, precioMax 50000 | sí · InterpreteDeReglasTest · EvalSetIATest |
| CP-32 | HU04 · CA2/CA3 | negativo | Alta | Gateway con modelo falso | Inyección o consulta con email | rechazada / aclarar, sin llamar al modelo | sí · GatewayIATest · Newman 04 |
| CP-33 | HU07 · CA3 | negativo | Media | WildFly | GET /admin/mensajeria/dlq como CLIENTE y como ADMIN | 403 / lista | sí · Newman 03 |
| CP-34 | RNF-01 · — | positivo | Alta | Push a la rama | Correr el pipeline | 7 jobs en verde en < 15 min | sí · GitHub Actions (CI) |
| CP-35 | HU04 · CA3 | borde | Media | Misma IP | 31 consultas de IA en un minuto | La 31.ª → 429 con Retry-After; otra IP no se ve afectada | sí · LimiteDeConsultasTest |
| CP-36 | HU05 · CA2 | borde | Media | Pedido ya PROCESADO | Replay con la misma clave | Devuelve el estado ACTUAL | sí · resiliencia.sh (R1) · Newman 02 |
| CP-37 | HU01 · CA3 | negativo | Media | WildFly | /productos/abc, ?precioMax=abc, facetas?precioMax=xyz | 400 en los tres | sí · Newman 00 |
| CP-38 | HU02 · CA1 | positivo | Alta | WildFly | Recorrido completo de la interfaz | Búsqueda, ingreso, compra y consulta correctos | sí · E2E-01..06 (Playwright) |
| CP-39 | HU06 · CA1/CA2 | positivo | Alta | Pedido PROCESADO | Confirmar dos veces | Un único PedidoConfirmado con el contrato del diseño | sí · EventosPedidoTest |
| CP-40 | HU06 · CA1 | borde | Media | Evento publicado | El mismo evento llega dos veces a cada suscriptor | Cada uno lo procesa una vez | sí · EventosPedidoTest · AdaptadoresMensajeriaTest |
| CP-41 | HU06 · CA4 | negativo | Alta | Broker caído | Confirmar | 200 CONFIRMADO; evento pendiente que sale al volver | sí · EventosPedidoTest |
| CP-42 | HU04 · CA4 | negativo | Media | Proveedor fallando | 10 fallas seguidas | Circuito abierto 30 s; semiabierto deja una prueba | sí · CircuitoIATest |
| CP-43 | HU07 · CA4 | positivo | Media | IA habilitada | Apagarla en caliente y consultar | motivo deshabilitada y la búsqueda sigue | sí · GatewayIATest · Newman 03 |
| CP-44 | HU04 · CA1/CA3 | positivo | Alta | Eval set v1 | Correr el eval set en el pipeline | Exactitud ≥ 85 %, adversariales 100 %, formato 100 % | sí · EvalSetIATest |
| CP-45 | HU01 · CA3 | negativo | Baja | WildFly | Llamar /api/productos sin versión | 404 (sólo existe /api/v1) | manual (curl) |
| CP-46 | HU02 · CA5 | positivo | Alta | Base vacía | Migrar y volver a ejecutar Flyway | V1–V5 una sola vez; Hibernate valida sin generar DDL | sí · DatosJpaTest |
| CP-47 | HU02 · CA1 | positivo | Media | Base migrada | Guardar/leer ítems y aplicar State válido e inválido | Mapper conserva datos; transición inválida no cambia el pedido | sí · DatosJpaTest |
| CP-48 | HU05 · CA2/CA3 | borde | Alta | Base migrada | Repetir clave, variar huella, vencer 24 h, duplicar UNIQUE | Replay persistente, 422/409, reutilización tras vencer | sí · DatosJpaTest |
| CP-49 | HU02 · CA5 | negativo | Alta | Base migrada | Fallar después de escribir pedido, clave y outbox | Rollback completo de esa operación | sí · DatosJpaTest |
| CP-50 | HU02 · CA5 | negativo | Alta | Outbox con fila pendiente | Falla el publicador del relay y después funciona | Intentos persistidos; publicado una vez | sí · DatosJpaTest · ConsumidoresYRelayTest |
| CP-51 | HU03 · CA1 | borde | Alta | Base migrada | Duplicar idMensaje; fallar entre efecto e inbox | Duplicado descartado; rollback de estado e inbox juntos | sí · DatosJpaTest |
| CP-52 | HU06 · CA1 | borde | Media | Base migrada | Repetir evento en los 3 suscriptores y recrear el servicio | Un efecto persistido por suscriptor | sí · DatosJpaTest |
| CP-53 | HU03 · CA4 | negativo | Alta | WildFly | CLI dos veces, crear/confirmar, kill -9 con broker caído | Datasource idempotente; outbox/inbox sobreviven | sí · resiliencia.sh · evidencias/​persistencia-jpa.txt |
| CP-54 | HU02 · CA1 | positivo | Baja | PostgreSQL | Cambiar el datasource a PostgreSQL | Mismas migraciones y transacciones | manual (no ejecutado: fuera de alcance, ADR-014) |
| CP-55 | HU01 · CA1 | positivo | Alta | WildFly | Abrir la tienda y buscar «auriculares» en el navegador | Catálogo visible, fichas y resultados; 0 violaciones de CSP en consola | sí · e2e/​tests/​criticos.spec.mjs (E2E-01) |
| CP-56 | HU08 · CA1 | positivo | Alta | WildFly | Registrar cuenta nueva → agregar → confirmar → Mis pedidos | Cuenta creada con JWT, pedido recibido, 1 fila en Mis pedidos | sí · e2e/​tests/​criticos.spec.mjs (E2E-02) |
| CP-57 | HU08 · CA3 | negativo | Alta | WildFly | Ingresar con correo inexistente y clave incorrecta | «Correo o contraseña incorrectos», sin token | sí · e2e/​tests/​criticos.spec.mjs (E2E-03) |
| CP-58 | HU07 · CA3 | negativo | Alta | Cuentas CLIENTE y ADMIN | Abrir el menú de cuenta con cada rol | CLIENTE sin panel de administración; ADMIN lo abre | sí · e2e/​tests/​criticos.spec.mjs (E2E-04) |
| CP-59 | HU02 · CA2 | negativo | Alta | Sesión iniciada | Alterar el token y confirmar la compra | Se abre el ingreso; el carrito sigue intacto | sí · e2e/​tests/​criticos.spec.mjs (E2E-05) |
| CP-60 | HU04 · CA1 | positivo | Media | WildFly sin proveedor de IA | Buscar «auriculares baratos hasta 300 mil» con la varita | Fichas audio/300000 (modelo o reglas) | sí · e2e/​tests/​criticos.spec.mjs (E2E-06) |
| CP-61 | RNF-04 · — | borde | Media | WildFly | Tienda a 360, 768 y 1280 px con axe (WCAG 2.2 AA) | 0 violaciones críticas/serias; sin scroll horizontal | sí · e2e/​tests/​accesibilidad.spec.mjs |
| CP-62 | HU01 · CA1-CA4 | negativo | Alta | WildFly | Carpeta 00 de la colección (15 requests) | Cada endpoint público con éxito y error | sí · api/​GOMARKET.postman_collection.json |
| CP-63 | HU08 · CA1-CA5 | negativo | Alta | WildFly | Carpeta 01: registro, login, roles, JWT alterado/none/vencido | 201/200/409/400/401/403 según el caso | sí · api/​GOMARKET.postman_collection.json |
| CP-64 | HU02 · CA1-CA4 | negativo | Alta | WildFly | Carpeta 02: Idempotency-Key, ETag, State, BOLA | 202/400/401/403/404/409/412/422 según el caso | sí · api/​GOMARKET.postman_collection.json |
| CP-65 | HU07 · CA1-CA4 | negativo | Media | WildFly | Carpeta 03: administración | 200 ADMIN, 403 CLIENTE, 401 sin token, 400 cuerpo inválido | sí · api/​GOMARKET.postman_collection.json |
| CP-66 | HU04 · CA1-CA3 | negativo | Alta | WildFly | Carpeta 04: consulta, vacía, inyección, PII, JSON roto | sugerencia / invalida / rechazada / aclarar / 400 | sí · api/​GOMARKET.postman_collection.json |
| CP-67 | HU08 · CA4 | borde | Alta | Cuenta nueva | 5 logins fallidos y un 6.º con la clave correcta | 401 ×5 y 429 con Retry-After | sí · api/​GOMARKET.postman_collection.json (carpeta 05) |
| CP-68 | RNF-05 · — | negativo | Alta | WildFly, token CLIENTE | Schemathesis: ejemplos + fuzzing sobre catálogo, pedidos e IA | 642 casos: código documentado, Content-Type, esquema, nunca 5xx | sí · scripts/​pruebas/​contrato.sh |
| CP-69 | RNF-05 · — | negativo | Media | WildFly, token ADMIN | Schemathesis sobre /admin/*, /auth/usuarios y confirmar | 315 casos conformes al contrato | sí · scripts/​pruebas/​contrato.sh |
| CP-70 | HU03 · CA4 | negativo | Alta | Consumidor frenado | kill -9 con 3 pedidos en la cola, levantar, reintentar con la misma clave | 3 PROCESADO; replay = mismo id | sí · scripts/​pruebas/​resiliencia.sh (R1) |
| CP-71 | HU07 · CA1 | negativo | Alta | Usuario JMS de prueba | Mensaje veneno | En la DLQ tras 3 entregas | sí · scripts/​pruebas/​resiliencia.sh (R2) |
| CP-72 | HU01/HU02/HU03 · — | borde | Alta | WildFly, cuenta cliente | k6: 50 VU × 5 min sobre GET /productos, POST /pedidos, GET /pedidos/{id} | p95 < 500 ms, errores < 1 % | sí · carga/​carga.js |
| CP-73 | RNF-03 · — | negativo | Alta | WildFly, token ADMIN | ZAP baseline + activo autenticado sobre el OpenAPI | 0 alertas High | sí · scripts/​pruebas/​zap.sh |
| CP-74 | RNF-03 · — | negativo | Alta | Repo clonado con todo el historial | gitleaks git | 0 secretos (5 falsos positivos justificados en .gitleaksignore) | sí · job seguridad |
| CP-75 | RNF-03 · — | negativo | Alta | WAR empaquetado | Trivy sobre pom.xml y el WAR | 0 CVE altas o críticas | sí · job seguridad |
| CP-76 | RNF-02 · — | positivo | Alta | SonarQube efímero | Análisis + Quality Gate de la cátedra | Gate OK: rating A confiabilidad y seguridad, 0 vulnerabilidades, dup ≤ 3 %, hotspots 100 % | sí · job sonarqube |
| CP-77 | RNF-01 · — | positivo | Alta | Runner sin WildFly ni setup-java | ./scripts/levantar.sh | Sistema arriba en < 15 min (medido 136 s local) | sí · job sistema |
| CP-78 | RNF-01 · — | positivo | Media | Runner con Docker | docker compose up --build | Healthcheck OK y catálogo responde | sí · job docker |
| CP-79 | HU06 · CA3 | negativo | Alta | — | Los 49 pares estado × evento | 17 válidos al estado esperado; 32 inválidos → 409 sin cambiar el pedido | sí · MatrizDeTransicionesTest |
| CP-80 | HU08 · CA5 | negativo | Alta | — | JWT malformado, alg=none, otra clave, otro emisor, rol desconocido, vencido en el segundo exacto | 401 en todos; un segundo antes, válido | sí · JwtInvalidosTest |
| CP-81 | HU04 · CA5 | negativo | Alta | — | Salida del modelo con HTML, control, categoría/orden/precio fuera de contrato | Descartada → fallback | sí · ValidacionSalidaModeloTest |
| CP-82 | HU09 · CA1/CA3 | positivo | Alta | Dos clientes con pedidos | GET /pedidos con cada token y sin token | Sólo los propios (máx. 50) / 401 | sí · Newman 02 · E2E-02 |
| CP-83 | HU07 · CA2 | borde | Media | Mensaje en la DLQ | Reprocesar con pedido esperando / ya avanzado / sin pedido / id inexistente | 200 y sale de la DLQ / 409 / 422 / 404 | sí · ReprocesoDlqTest · Newman 03 |
| CP-84 | RNF-03 · — | negativo | Alta | — | Cabeceras en tienda, API y raíz del servidor | CSP sin unsafe-*, HSTS, nosniff, DENY; sin CORS | sí · CabecerasDeSeguridadFilterTest · Newman · ZAP |
| CP-85 | HU02 · CA2 | borde | Media | API que no responde | Cualquier llamada del front | Se corta a los 10 s con mensaje claro (SEC-07) | sí · cliente-http.test.mjs |
| CP-86 | HU07 · CA3 | negativo | Media | ADMIN | PUT /admin/ia/habilitada con {} | 400 y la IA no cambia | sí · Newman 03 |
| CP-87 | HU04 · CA2 | negativo | Alta | — | Consulta con tarjeta «4111 1111 1111 1111» o con guiones | aclarar, sin llamar al proveedor | sí · GatewayIATest · Newman 04 |
| CP-88 | HU01 · CA3 | borde | Baja | — | Búsqueda de 100 y de 101 caracteres | 100 → 200; 101 → 400 | sí · Newman 00 |
| CP-89 | RNF-02 · — | positivo | Alta | — | PIT sobre *.domain y *.service | Mutation score ≥ 60 % | sí · pitest-maven (job backend) |
| CP-91 | HU08 · CA1 | borde | Alta | Base migrada (V5) | Registrar, reiniciar (EntityManager nuevo / kill -9) e ingresar; re-registrar el mismo correo con rol ADMIN | La cuenta sobrevive; el re-registro no la pisa ni escala el rol | sí · UsuarioJpaTest · resiliencia.sh (R1) |
| CP-92 | HU09 · CA2 | borde | Media | Cliente sin pedidos | Abrir «Mis pedidos»; además, datos con HTML en la lista | «Todavía no hiciste ningún pedido»; el HTML de los datos se muestra escapado | sí · usuario-view.test.mjs |
| CP-93 | HU02 · CA6 | positivo | Alta | Producto con stock 34 | Comprar 2 unidades y después cancelar el pedido | Stock 34 → 32 al comprar y vuelve a 34 al cancelar; confirmar no devuelve | sí · ReservaDeStockTest · InventarioJpaTest |
| CP-94 | HU02 · CA6 | borde | Alta | Producto con 1 unidad | Dos compras simultáneas de esa unidad | Una 202 y la otra 400; el stock queda en 0, nunca negativo | sí · InventarioJpaTest (concurrencia) · prueba en vivo |
| CP-95 | HU08 · CA4 | negativo | Alta | Cuenta admin | 5 fallos desde la IP A; ingreso correcto desde la IP B; 20 fallos con cuentas distintas desde la IP C | A bloqueada; B entra; C bloqueada para cualquier cuenta | sí · BloqueoPorIpTest |
| CP-96 | RNF-03 · — | borde | Media | WildFly | Cuerpo de 64 KB y de 100 KB a la API | 64 KB pasa; 100 KB → 413 en Problem Details | sí · TamanioMaximoFilterTest · prueba en vivo |
| CP-97 | HU07 · CA2 | borde | Alta | Mensaje en la DLQ | Reiniciar el servidor (kill -9) y listar / reprocesar la DLQ | El mensaje sigue listado y se encuentra para reprocesar (buzón en H2, V7) | sí · BuzonMensajesMuertosJpaTest · resiliencia.sh (R3) |
| CP-98 | HU06 · CA3 | negativo | Alta | Pedido PROCESADO visto por el admin | Otro operador lo cancela entre la lectura y el confirmar con If-Match | 412 y el cambio del otro queda intacto (comparación y escritura en la misma transacción) | sí · IfMatchAtomicoTest |
| CP-90 | HU06 · CA1 | borde | Media | — | Suscriptores del tópico y DLQ con mensajes duplicados o ilegibles | Idempotentes; ilegible → rollback; la DLQ nunca relanza | sí · AdaptadoresMensajeriaTest |

**98 casos:** 24 positivos, 49 negativos y 25 de borde. **Negativos + borde = 76%** (mínimo exigido: 40 %). Automatizados: 96 de 98 (98%).
