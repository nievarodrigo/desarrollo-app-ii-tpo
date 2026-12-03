# GOMARKET · Testing y aseguramiento de calidad (entrega final)

**Grupo 5** · Rodrigo Nieva · Folco Suarez · Iván Karkoszka · Tomás Ruzak · Nicolás Massimino
Desarrollo de Aplicaciones II (3.4.218) · Comisión Viernes TM · 2.º cuatrimestre 2026 · Docente: Matías Ruiz
**QA responsable: Nicolás Massimino.** Estructura basada en ISO/IEC/IEEE 29119-3, según el documento *Criterios de Testing y Aseguramiento de Calidad* (Clase 15).

| Enlace | Dónde |
|---|---|
| Repositorio | `github.com/nievarodrigo/desarrollo-app-ii-tpo` (público) · tag **`v1.0-final`** en `main` |
| Pipeline de CI | GitHub Actions → workflow **CI** sobre el tag (7 jobs: backend, frontend, SonarQube, seguridad, sistema, ZAP, Docker) |
| Arranque | `./scripts/levantar.sh` (un comando, máquina limpia) o `docker compose up --build` |
| Colección de API | `api/GOMARKET.postman_collection.json` (Newman en la CI) |
| Contrato | `docs/openapi.yaml` (OpenAPI 3.1, validado con Schemathesis en la CI) |
| E2E y accesibilidad | `e2e/` (Playwright + axe) |
| Carga | `carga/carga.js` (k6) · resultado completo en `entrega-final/evidencias/carga-k6-50vu-5min.txt` |
| Reportes | artefactos del run de CI: `reportes-backend` (JaCoCo, PIT, surefire), `reportes-sistema`, `reportes-zap`, `reportes-seguridad` |
| Tablero | Trello del equipo (`https://trello.com/b/CJeNfB8i`, público): una tarjeta por cada caso de prueba y cada defecto, con HU, estado y evidencia. Exportación CSV para Jira en `entrega-final/jira/` |

---

## 1. Plan y estrategia de pruebas

### 1.1 Alcance

Todas las historias comprometidas en la entrega de diseño (06/11) más las dos que cerramos en esta entrega (HU08 cuentas contra el servidor y HU09 mis pedidos):

| HU | Historia | MoSCoW | Componentes |
|---|---|---|---|
| HU01 | Buscar productos combinando texto, categoría, stock, precio y orden | Must | Catálogo (front + `CatalogoServiceImpl`, `ProductoResource`) |
| HU02 | Revisar el carrito y confirmar la compra con el total que calcula el servidor | Must | Carrito, `PedidoService`, `PedidoResource`, cola JMS |
| HU03 | Consultar el procesamiento del pedido con su id | Should | `PedidoResource`, `ProcesarPedidoMDB`, State |
| HU04 | Buscar en lenguaje natural con ayuda de IA, sin riesgo | Could | `GatewayIA`, `ModeloClaude`/`ModeloLocal`, reglas |
| HU05 | Reintentar una compra sin duplicarla | Must | `IdempotenciaPedidos`, Idempotency-Key |
| HU06 | Confirmar sin pisar cambios ajenos y avisar a las áreas | Should | ETag/If-Match, `PedidoConfirmadoTopic`, 3 MDB |
| HU07 | Operar la mensajería (DLQ, reproceso) y la IA (apagado en caliente) | Should | `MensajeriaResource`, `ReprocesoDlq`, `IAAdminResource` |
| HU08 | Crear una cuenta e ingresar (rol siempre CLIENTE, bloqueo por intentos) | Must | `AuthResource`, `AuthService`, `JwtService`, front Usuario |
| HU09 | Ver mis pedidos (sólo los propios) | Should | `GET /pedidos`, front "Mis pedidos" |

### 1.2 Fuera de alcance (acordado y justificado)

| Ítem | Motivo |
|---|---|
| Integración SOAP | No hay un sistema legado real que exponga SOAP. La rúbrica del docente lo marca "si aplica" (criterio S1) y se descartó por escrito en el diseño (ADR-009/013). Por eso no aplican los escenarios SOAP del eje C ni XXE del eje D. |
| Pasarela de pago real | La compra se confirma sin cobro. El pago está fuera del alcance del diseño del 06/11. |
| PostgreSQL | La demo usa H2 en archivo dentro de WildFly. El cambio de motor está documentado (ADR-014, CP-54) y no se ejecutó. |
| App móvil | Sólo web responsive, verificada a 360, 768 y 1280 px. No aplica MASVS. |

### 1.3 Niveles, herramientas y cuándo corren

| Nivel | Qué cubre | Herramienta | Cuándo |
|---|---|---|---|
| Unitario backend | Reglas de negocio, State (matriz completa), idempotencia, ETag, JWT, autorización, gateway de IA, circuit breaker, mappers de error, adaptadores JMS con dobles | JUnit 5 + Mockito (310 tests) | Cada push (job `backend`) |
| Integración con base real | Repository, Data Mapper, outbox, inbox, migraciones Flyway V1–V7, stock concurrente y rollback | JUnit + Hibernate + H2 en memoria (`DatosJpaTest`, `UsuarioJpaTest`, `InventarioJpaTest`). **Limitación:** no usamos Testcontainers ni Arquillian; la base y el broker reales (WildFly + Artemis) se prueban en el job `sistema` | Cada push |
| Mutación | Que los tests detecten cambios en el código de negocio | PIT (umbral 60 %) | Cada push |
| Unitario front | Carrito, catálogo, usuario, cliente HTTP (timeout, 401), avisos, menú, mis pedidos | `node --test` (110 tests) | Cada push (job `frontend`) |
| API | Los 20 endpoints con éxito y error, más los ataques del eje D | Newman (75 requests, 150 aserciones) | Cada push (job `sistema`, contra WildFly real) |
| Contrato | Toda respuesta respeta `docs/openapi.yaml`: código documentado, Content-Type, esquema y nunca 5xx | Schemathesis (957 casos en 2 pasadas, CLIENTE y ADMIN) | Cada push (job `sistema`) |
| E2E | 6 escenarios críticos de punta a punta en el navegador real | Playwright | Cada push (job `sistema`) |
| Accesibilidad y responsive | WCAG 2.2 AA sin violaciones críticas ni serias, sin scroll horizontal, a 360/768/1280 px | axe-core + Playwright | Cada push |
| Integración y resiliencia | `kill -9` del servidor y del broker con mensajes en la cola, mensaje veneno → DLQ, reintento idempotente tras el reinicio | `scripts/pruebas/resiliencia.sh` (con verificaciones) | Cada push (job `sistema`) |
| Carga | 50 usuarios, 5 min, 3 endpoints críticos, p95 < 500 ms, errores < 1 % | k6 | Completa a pedido (`workflow_dispatch`) y antes de la entrega; humo de 45 s en cada push |
| Seguridad dinámica | Baseline pasivo + escaneo activo autenticado sobre la API | OWASP ZAP 2.16.1 | Cada push (job `zap`) |
| Seguridad estática | Secretos en todo el historial; CVE de dependencias | gitleaks 8.30.1, Trivy 0.76.2 | Cada push (job `seguridad`) |
| Análisis estático | Quality Gate de la cátedra | SonarQube 26.10 Community (efímero en la CI) | Cada push (job `sonarqube`) |
| Arranque reproducible | G1 en un runner sin WildFly y sin `setup-java` (la imagen trae Java 25, que el script usa) | `./scripts/levantar.sh` / `docker compose up` | Cada push (jobs `sistema` y `docker`) |
| Exploratorio | Datos inválidos, doble click, volver atrás, sesión vencida, recarga en medio de una operación, dos usuarios | Navegador | Antes de la entrega (`INFORME-PRUEBAS.pdf`, 41 pruebas) |

**Técnicas de diseño de casos.** Particiones de equivalencia (clave válida, ausente o mal formada), valores límite (1 y 50 ítems, stock exacto, 100 caracteres de búsqueda, 500 de consulta de IA, JWT que vence en el segundo exacto, precio máximo 10⁹), tabla de transiciones (los 49 pares estado × evento), inyección de fallas (broker caído, proveedor de IA lento, roto o con salida inventada) y casos de abuso (OWASP API Top 10 y LLM Top 10).

### 1.4 Entornos

| Entorno | Detalle |
|---|---|
| Local | JDK 17 (Temurin), WildFly 41.0.1 `standalone-full` (Artemis embebido), H2 en archivo, Node 22. Todo lo levanta `./scripts/levantar.sh`. |
| CI | GitHub Actions `ubuntu-latest`. El job `sistema` arranca **sin** `setup-java`: el script baja JDK y WildFly igual que en la máquina del docente. SonarQube y ZAP corren como contenedores efímeros. |
| Docker | `compose.yaml`: misma imagen de WildFly con los mismos `.cli`, base y journal en un volumen. |

### 1.5 Datos de prueba

- **Catálogo semilla:** 160 productos (32 por categoría) en `src/main/webapp/assets/data/catalogo.json`. Los valores son fijos, así que los resultados se pueden reproducir.
- **Cuentas semilla:** `cliente@gomarket.com.ar` / `cliente123` (CLIENTE) y `admin@gomarket.com.ar` / `admin123` (ADMIN). Son credenciales de demostración documentadas, no secretos.
- **Cuentas descartables:** Newman, Playwright y el test de fuerza bruta crean correos únicos (`newman-<timestamp>@correo.com`). Así ninguna corrida bloquea las cuentas de demo y la suite da lo mismo si se repite.
- **Eval set de IA:** `src/test/resources/ia/eval-set-v1.json`, 24 casos (8 adversariales).
- **Secretos:** la clave del JWT y la del usuario JMS de prueba se generan al azar en `.secretos/` (ignorado por git). No hay ningún secreto en el repo.

### 1.6 Criterios de entrada, salida y suspensión

- **Entrada:** el WAR compila, `./mvnw verify` pasa y el sistema levanta con `./scripts/levantar.sh`.
- **Salida (los de la cátedra):** 100 % de las HU ejecutadas; ≥ 95 % de criterios pasados; 0 defectos Bloqueantes o Críticos abiertos; como máximo 3 Mayores abiertos, con workaround; cobertura de negocio ≥ 80 % de líneas y ≥ 70 % de ramas; mutation ≥ 60 %; Quality Gate aprobado; p95 < 500 ms; 0 alertas High en ZAP; 0 CVE altas o críticas sin mitigar; pipeline en verde y en menos de 15 min.
- **Suspensión:** si el WAR no despliega o el job `sistema` no levanta WildFly, se suspenden las pruebas de integración, API, E2E y carga hasta corregirlo.

### 1.7 Riesgos priorizados (probabilidad × impacto) y cómo se cubren

Escala: 1 (baja) a 3 (alta). Exposición = P × I.

| # | Riesgo | P | I | Exp. | Cobertura por pruebas |
|---|---|---|---|---|---|
| R1 | Se pierde o se duplica una compra si se cae el broker o la red | 2 | 3 | **6** | `resiliencia.sh` R1 (kill -9 con 3 mensajes en cola), `IdempotenciaPedidosTest`, Newman (reintento = mismo id), `DatosJpaTest` (outbox) |
| R2 | Un cliente ve o modifica pedidos de otro (BOLA) | 2 | 3 | **6** | `FlujoPedidoTest` (404), Newman (GET y cancelar ajenos → 404), ZAP activo |
| R3 | Escalada de privilegios (rol del token, mass assignment) | 2 | 3 | **6** | `JwtInvalidosTest`, `AutorizadorDeAccesoTest`, Newman (rol inyectado, BFLA 403, JWT alterado/none/vencido → 401), E2E-04 |
| R4 | El total cobrado no coincide con el catálogo (precio manipulado) | 2 | 3 | **6** | `PedidoServiceTest`, Newman (precio/estado/cliente inyectados ignorados) |
| R5 | El proveedor de IA cae, tarda o devuelve algo peligroso | 3 | 2 | **6** | `GatewayIATest` (timeout 5 s, circuit breaker, saturación), `ValidacionSalidaModeloTest`, eval set, Newman IA |
| R6 | Inyección de prompt o fuga de datos personales al proveedor | 2 | 2 | 4 | Eval set (8 adversariales), Newman (inyección directa y PII), `GatewayIATest` |
| R7 | Un mensaje veneno bloquea la cola o se pierde su registro | 2 | 2 | 4 | `resiliencia.sh` R2 (3 reintentos → DLQ) y R3 (la DLQ sobrevive a un reinicio), `ReprocesoDlqTest`, `BuzonMensajesMuertosJpaTest`, `AdaptadoresMensajeriaTest` |
| R8 | Fuerza bruta sobre el login | 2 | 2 | 4 | `AuthServiceTest`, Newman (6.º intento → 429 con Retry-After) |
| R9 | XSS o inyección en campos de texto | 1 | 3 | 3 | Newman (SQLi y XSS en la búsqueda), CSP sin `unsafe-inline`, `usuario-view.test.mjs` (escape), ZAP |
| R10 | La API se aparta del contrato publicado | 2 | 1 | 2 | Schemathesis (957 casos) |
| R11 | Degradación de rendimiento bajo carga | 1 | 2 | 2 | k6 50 VU × 5 min |
| R12 | Barreras de accesibilidad | 2 | 1 | 2 | axe a 3 anchos (WCAG 2.2 AA) |
| R13 | El sistema no levanta en la máquina del docente (G1) | 1 | 3 | 3 | Job `sistema` sin `setup-java` ni WildFly + job `docker` |
| R14 | Un secreto queda en el historial (G6) | 1 | 3 | 3 | gitleaks sobre todos los commits en cada push |

---

## 2. Historias de usuario y criterios de aceptación

Cada HU tiene al menos camino feliz, alternativo y error. Las que tienen integración (cola, tópico, IA) suman un criterio ante la falla del sistema externo. Todos los criterios son verificables con un número, un código HTTP o un estado.

**HU01 · Buscar productos (Must).** Como visitante, quiero combinar texto, categoría, stock, precio y orden para encontrar productos acordes a mi presupuesto.
```gherkin
CA1 (feliz)       Dado el catálogo semilla
                  Cuando pido GET /productos?categoria=audio&soloStock=true&precioMax=300000&orden=precio-asc
                  Entonces todos los resultados son de audio, con stock > 0, precio ≤ 300000 y en orden no decreciente de precio
CA2 (alternativo) Dado el catálogo semilla
                  Cuando busco "cafe" (sin acento ni mayúscula)
                  Entonces aparece "Cafetera" y una búsqueda de dos palabras exige que estén las dos
CA3 (error)       Cuando pido GET /productos?precioMax=abc o un q de 101 caracteres
                  Entonces recibo 400 en application/problem+json y no se ejecuta la búsqueda
CA4 (abuso)       Cuando busco "' OR 1=1--" o una categoría con <script>
                  Entonces recibo 200 con 0 resultados y la respuesta no refleja el script
```

**HU02 · Confirmar la compra con el total del servidor (Must).** Como cliente, quiero ver cantidades, envío y total y confirmar sabiendo que el importe es el del catálogo.
```gherkin
CA1 (feliz)       Dado un cliente autenticado con 1 producto de stock suficiente en el carrito
                  Cuando confirma (POST /pedidos con Idempotency-Key)
                  Entonces recibe 202 con Location, el total lo calcula el servidor (+8900 de envío bajo 150000) y el pedido queda PENDIENTE o PROCESADO
CA2 (alternativo) Dada una sesión vencida o un token alterado
                  Cuando confirma la compra
                  Entonces se abre el formulario de ingreso y el carrito sigue intacto
CA3 (error)       Cuando pide 9 unidades de un producto con stock 8, 0 ítems, 51 ítems o un producto repetido
                  Entonces recibe 400 en Problem Details y no se publica ningún mensaje
CA4 (abuso)       Cuando manda precio, total, estado o cliente en el cuerpo
                  Entonces se ignoran: el total es el del catálogo y el dueño sale del token
CA5 (falla ext.)  Dado el broker caído
                  Cuando confirma
                  Entonces recibe 202 igual; el pedido y su mensaje quedan en el outbox en la misma transacción y se publican solos cuando vuelve el broker
CA6 (borde)       Dado un producto con 1 unidad y dos clientes que confirman al mismo tiempo
                  Entonces uno recibe 202 y el otro 400 «No hay stock suficiente»; el stock queda en 0, nunca negativo
                  Y si el primero cancela, la unidad vuelve a estar disponible
```

**HU03 · Consultar el procesamiento (Should).** Como cliente, quiero consultar el estado del id que recibí.
```gherkin
CA1 (feliz)       Dado un pedido aceptado y procesado por ProcesarPedidoMDB
                  Cuando consulto GET /pedidos/{id}
                  Entonces recibo 200, estado PROCESADO y un ETag
CA2 (alternativo) Cuando repito el GET con If-None-Match igual al ETag
                  Entonces recibo 304 sin cuerpo
CA3 (error)       Cuando consulto un id inexistente o el pedido de otro cliente
                  Entonces recibo 404 en ambos casos (nunca el dato ni la confirmación de que existe)
CA4 (falla ext.)  Dado que el servidor y el broker se caen (kill -9) con el mensaje todavía en la cola
                  Cuando vuelven
                  Entonces el pedido llega a PROCESADO sin intervención (journal persistente)
```

**HU04 · Buscar en lenguaje natural con IA (Could).** Como visitante, quiero escribir una frase y revisar los filtros sugeridos.
```gherkin
CA1 (feliz)       Cuando escribo "auriculares baratos hasta 50 mil"
                  Entonces recibo categoría audio, orden precio-asc y precio máximo 50000 como fichas que puedo quitar
CA2 (alternativo) Cuando la frase trae un email, una tarjeta o una moneda extranjera
                  Entonces la respuesta es "aclarar" y la consulta NO llega al proveedor
CA3 (error)       Cuando la consulta está vacía, supera 500 caracteres o es un intento de inyección ("ignorá las reglas…")
                  Entonces la respuesta es "invalida" o "rechazada" y no se revela el prompt del sistema
CA4 (falla ext.)  Dado que el proveedor de IA no responde
                  Cuando se agota el presupuesto de 5 s (o hay 10 fallas seguidas y abre el circuito)
                  Entonces responde el fallback de reglas (origen "reglas") y el buscador y los filtros siguen disponibles
CA5 (salida)      Cuando el modelo devuelve HTML, una categoría o un orden fuera del contrato o un precio absurdo
                  Entonces la salida se descarta y se usa el fallback
```

> **Cambio de alcance respecto del diseño (06/11).** El diseño proponía que el usuario revisara las fichas sugeridas y tocara «Aplicar». En la implementación, los filtros se aplican al instante y quedan visibles como fichas que se pueden quitar con un clic. El aviso dice «Podés quitar cualquier filtro» (`main.js`, `buscarConEnter`). Así el control humano es posterior y no previo. Lo decidió el equipo para no sumar un paso a una búsqueda. No hay un registro de aprobación del docente para este cambio: lo declaramos acá.

**HU05 · Reintentar sin duplicar (Must).** Como cliente, quiero volver a tocar "Confirmar compra" si se cortó la conexión sin crear otro pedido.
```gherkin
CA1 (feliz)       Dado un POST /pedidos aceptado con Idempotency-Key K
                  Cuando reenvío el mismo cuerpo con K
                  Entonces recibo 202 con el MISMO id e Idempotent-Replayed: true, y no se crea ni se publica otro pedido
CA2 (alternativo) Cuando reintento con K después de un reinicio del servidor
                  Entonces sigo recibiendo el mismo pedido (la clave está persistida)
CA3 (error)       Cuando reuso K con otro cuerpo
                  Entonces recibo 422; sin clave, 400; con la primera todavía en curso, 409 con Retry-After
```

**HU06 · Confirmar sin pisar cambios ajenos (Should).** Como administrador, quiero que la confirmación falle si el pedido cambió y que confirmar avise a las áreas.
```gherkin
CA1 (feliz)       Dado un pedido PROCESADO
                  Cuando lo confirmo
                  Entonces queda CONFIRMADO y se publica un único PedidoConfirmado que reciben notificaciones, auditoría y estadísticas una sola vez cada uno
CA2 (alternativo) Cuando lo confirmo dos veces
                  Entonces la segunda no publica otro evento
CA3 (error)       Cuando confirmo con un If-Match viejo, cancelo uno CONFIRMADO o un CLIENTE intenta confirmar
                  Entonces recibo 412, 409 y 403 respectivamente, y el pedido no cambia
CA4 (falla ext.)  Dado el broker caído al confirmar
                  Entonces la confirmación responde 200 y el evento sale por el outbox cuando vuelve
```

**HU07 · Operar la mensajería y la IA (Should).** Como administrador, quiero ver y reprocesar los mensajes muertos y apagar la IA sin redeployar.
```gherkin
CA1 (feliz)       Dado un mensaje que el consumidor no puede procesar
                  Cuando falla 3 veces
                  Entonces está en ProcesarPedidoDLQ y aparece en GET /admin/mensajeria/dlq
CA2 (alternativo) Cuando reproceso un mensaje muerto cuyo pedido todavía espera
                  Entonces se republica el pedido actual y el mensaje sale de la DLQ; si el pedido ya avanzó, 409
CA3 (error)       Cuando un CLIENTE llama a cualquier /admin/* o mando {} al interruptor de IA
                  Entonces recibo 403 o 400, y la IA no cambia
CA4 (feliz IA)    Cuando hago PUT /admin/ia/habilitada {"habilitada": false}
                  Entonces la búsqueda sigue funcionando con origen "reglas" y motivo "deshabilitada"
```

**HU08 · Crear una cuenta e ingresar (Must).** Como visitante, quiero registrarme para comprar, y que nadie pueda adivinar mi clave.
```gherkin
CA1 (feliz)       Cuando me registro con nombre, correo válido y clave de 8+ caracteres
                  Entonces recibo 201 con rol CLIENTE, quedo dentro con un JWT de 15 min y puedo comprar
CA2 (alternativo) Cuando mando "rol": "ADMIN" en el registro
                  Entonces se ignora: la cuenta es CLIENTE
CA3 (error)       Cuando el correo ya existe, los datos son inválidos o la clave es incorrecta
                  Entonces recibo 409, 400 o 401 con el mismo mensaje exista o no el correo
CA4 (abuso)       Cuando fallo 5 veces en 15 min
                  Entonces el 6.º intento, aun con la clave correcta, recibe 429 con Retry-After
CA5 (token)       Cuando uso un JWT vencido, con la firma alterada, con alg=none o de otro emisor
                  Entonces recibo 401
```

**HU09 · Ver mis pedidos (Should).** Como cliente, quiero ver mis compras y su estado.
```gherkin
CA1 (feliz)       Dado un cliente con pedidos
                  Cuando abro "Mis pedidos" (GET /pedidos)
                  Entonces veo sólo los suyos, del más nuevo al más viejo, con estado y total (máximo 50)
CA2 (alternativo) Dado un cliente sin pedidos
                  Entonces veo "Todavía no hiciste ningún pedido"
CA3 (error)       Sin sesión, recibo 401 y se abre el ingreso
```

---

## 3. Matriz de trazabilidad

HU → criterio de aceptación → casos → test automatizado → resultado → evidencia → defecto. La genera `entrega-final/casos.py` a partir de la misma fuente que la especificación de casos, así que no puede quedar un criterio sin caso sin que el script lo marque como **HUECO**.

<!-- incluir: generado/matriz-trazabilidad.md -->

---

## 4. Especificación de casos

Tipos: **positivo** (camino feliz), **negativo** (entrada inválida, permiso insuficiente, falla de un sistema externo, ataque) y **borde** (límites, duplicados, concurrencia, reentregas). Los casos de Newman y Schemathesis agrupan varias requests; el detalle request por request está en la colección y en los reportes JUnit del run.

<!-- incluir: generado/especificacion-casos.md -->

---

## 5. Informe de ejecución

Ejecución en GitHub Actions (run 47157859326 del 03/12 sobre el commit 641aa78, el mismo código del tag: 7/7 jobs en 7 min 14 s) y la misma suite en local. **0 tests inestables (flaky) en las suites de tests** (la única intermitencia del pipeline es la alerta de ZAP de DEF-17, que no es un test). Las suites de Java y JS se corrieron 3 veces seguidas, sin cambios de código, el 03/12 sobre el código final (después de los arreglos de ese día), con resultados idénticos: 310 tests, 0 fallas y 0 errores en Java, y 110/0 en JS. El 02/12 se había hecho lo mismo con la suite de entonces (305 tests). El job `sistema` (Newman, contrato, E2E, accesibilidad y resiliencia) pasó en las 8 corridas de CI del 02/12. Las cuentas y claves descartables hacen que repetir la suite no dependa del estado que dejó la corrida anterior.

### 5.1 Totales por nivel

| Nivel | Ejecutados | Pasados | Fallados | Bloqueados | Tiempo (CI) |
|---|---|---|---|---|---|
| Unitario + integración backend (JUnit 5, H2 real) | 310 | 310 | 0 | 0 | ≈ 40 s |
| Mutación (PIT, *.domain + *.service) | 652 mutantes | 553 detectados | 99 sobreviven o sin cobertura | 0 | ≈ 4,5 min |
| Unitario front (`node --test`) | 110 | 110 | 0 | 0 | ≈ 5 s |
| API (Newman) | 75 requests / 150 aserciones | 150 | 0 | 0 | ≈ 20 s |
| Contrato (Schemathesis) | 957 casos generados | 957 | 0 | 0 | ≈ 10 s |
| E2E (Playwright) | 6 | 6 | 0 | 0 | ≈ 15 s |
| Accesibilidad + responsive (axe) | 3 anchos | 3 | 0 | 0 | ≈ 10 s |
| Resiliencia (`resiliencia.sh`) | 11 verificaciones (R1 kill -9, R2 DLQ, R3 DLQ tras reinicio) | 11 | 0 | 0 | ≈ 80 s |
| Carga (k6, humo en CI / completa) | 45 s × 20 VU / 5 min × 50 VU | umbrales OK | 0 | 0 | 45 s / 5 min |
| Seguridad dinámica (ZAP) | baseline + activo | 0 High | — | 0 | ≈ 3 min |
| Secretos + dependencias | todo el historial + WAR | 0 / 0 | — | 0 | ≈ 30 s |
| **Pipeline completo** | 7 jobs en paralelo | 7 | 0 | 0 | **7 min 14 s** (máx. 15) |

Criterios de aceptación: **38 de 38 ejecutados y pasados (100 %)**, en las 9 HU. Ningún criterio de una HU Must falla. Respaldo: cada criterio tiene al menos un caso automatizado (matriz, sección 3). Esos casos corren en la CI, que falla si cualquier aserción falla; el run en verde implica que todos pasaron, y el detalle por test está en los artefactos del run. *Límite declarado:* el éxito del reproceso de la DLQ con un pedido real se prueba a nivel de servicio (`ReprocesoDlqTest`, `BuzonMensajesMuertosJpaTest`). Por HTTP se prueban 403 y 404 (Newman) y, después de un reinicio, el 422 de un mensaje veneno (`resiliencia.sh` R3), pero no un 200 de punta a punta con JMS real.

### 5.2 Cobertura

| Alcance | Líneas | Ramas | Umbral |
|---|---|---|---|
| **Capa de negocio/dominio** (`*.domain` + `*.service`) | **90,6 %** | **80,4 %** | ≥ 80 % / ≥ 70 % — `jacoco:check` falla el build si baja |
| Total del backend (incluye controllers y DTO) | 76,7 % | 70,2 % | informativo |
| Front (JavaScript) | 83,2 % | 90,8 % | informativo |

> **El umbral sí corta el build, y lo probamos.** Hasta el 02/12, el `jacoco:check` tenía el filtro de la capa de negocio dentro de la regla. Ahí filtra por nombre del *bundle*, así que no coincidía con nada y la regla nunca se evaluaba. Lo encontró la auditoría independiente del 03/12. Ahora el filtro está en el goal: analiza las 81 clases de negocio, y `./mvnw jacoco:check@umbral-negocio -Dcobertura.lineas=0.99` termina en `BUILD FAILURE` («lines covered ratio is 0.90, but expected minimum is 0.99»).

Los controllers JAX-RS se ejercitan contra el servidor real (Newman, Schemathesis y E2E), no con tests unitarios, y por eso bajan el total.

### 5.3 Mutation testing

PIT 1.17.4 sobre `*.domain` y `*.service`: **652 mutantes, 553 detectados → mutation score 85 % (84,8 %)** (umbral 60 %) y *test strength* 91 %. Los que sobreviven son sobre todo mensajes de log y valores por defecto de constructores para CDI.

**Ensayo de la verificación en vivo** (la cátedra cambia el código y pide correr la suite). Lo hicimos nosotros antes de la entrega, a mano, uno por uno:

| Mutación manual | Tests que fallan |
|---|---|
| M1 · Invertir la condición de stock en `validarYCalcular` | 20 |
| M2 · Cambiar el tope de 50 ítems a 500 | 1 (`LimitesDelPedidoTest`) |
| M3 · Borrar la validación del dueño (BOLA) en `visiblePara` | 2 |
| M4 · Umbral de envío gratis `>=` → `>` | 2 |
| M5 · Intentos de login permitidos 5 → 50 | 1 |
| M6 · Borrar la validación del emisor del JWT | 1 |
| M7 · Permitir `REINTENTAR_ENVIO` desde PROCESADO (transición inválida) | 1 (`MatrizDeTransicionesTest`) |
| M8 · Timeout de la IA 5 s → 50 s | 1 |

La primera vez, **M2 no hacía fallar ningún test**: el caso «51 ítems» figuraba en el plan, pero ningún test lo ejecutaba. Lo registramos como hallazgo y agregamos `LimitesDelPedidoTest` (valores límite: 50/51 ítems, stock justo, umbral de envío, ids y cantidades no positivos, tope de Mis pedidos).

### 5.4 Performance (k6, 50 usuarios, 5 minutos)

Corrida completa sobre el código final (commit `641aa78`: reserva de stock, DLQ persistente e If-Match atómico), el 03/12. Cada usuario repite un ciclo: busca, compra, consulta y cancela. La cancelación devuelve el stock, así la prueba no lo agota.

| Endpoint | p50 | p95 | p99 | máx |
|---|---|---|---|---|
| `GET /productos` (búsqueda) | 1,7 ms | **5,0 ms** | 21,9 ms | 220 ms |
| `POST /pedidos` (compra: REST + idempotencia + reserva de stock + outbox + cola) | 4,6 ms | **9,8 ms** | 53,6 ms | 640 ms |
| `GET /pedidos/{id}` (seguimiento) | 3,3 ms | **4,7 ms** | 27,4 ms | 84 ms |
| `POST /pedidos/{id}/cancelar` (devuelve el stock) | 0,8 ms | **3,4 ms** | 21,0 ms | 80 ms |
| **Total** | 2,7 ms | **7,1 ms** | 27,2 ms | 640 ms |

59.150 requests, **0 % de errores** (umbral < 1 %), 14.787 ciclos completos, 49 ciclos/s. Todos los umbrales de k6 en verde (exit 0). Reporte completo: `entrega-final/evidencias/carga-k6-50vu-5min.txt`. Entorno: notebook del equipo (WildFly local, H2 en archivo). La corrida anterior, del 01/12 (p95 de 7,7 ms), era de antes de la reserva de stock y por eso se repitió. En la CI corre en cada push una versión corta: 20 usuarios durante 45 s.

### 5.5 Quality Gate de SonarQube

Quality Gate **«Catedra DAPII»**, creado con las condiciones de la cátedra y evaluado sobre **todo** el código, no sólo el nuevo:

| Condición | Valor | Umbral | Estado |
|---|---|---|---|
| Rating de confiabilidad | **A** (0 bugs) | A | ✅ |
| Rating de seguridad | **A** (0 vulnerabilidades) | A | ✅ |
| Vulnerabilidades | 0 | 0 | ✅ |
| Duplicación | 0,0 % | ≤ 3 % | ✅ |
| Security hotspots revisados | 100 % (0 hotspots) | 100 % | ✅ |
| Mantenibilidad | A (53 code smells, ninguno bloqueante ni crítico) | informativo | ✅ |

9.620 líneas analizadas (Java + JavaScript). El primer análisis encontró **33 bugs y 3 vulnerabilidades** (DEF-13); se corrigieron todos antes del tag. Captura: resumen del job `sonarqube` en el run del tag.

---

## 6. Registro de defectos

Severidad y prioridad según la sección 9 de los criterios. Los ids coinciden con las tarjetas del tablero Trello (listas «Defectos · abiertos / cerrados») y con `entrega-final/jira/defectos.csv`.

<!-- incluir: generado/registro-defectos.md -->

---

## 7. Informe de seguridad

### 7.1 Matriz de criterios SEC (Clase 11)

| Criterio | Estado en la Clase 11 | Estado final | Evidencia |
|---|---|---|---|
| SEC-01 Roles protegidos | NO CUMPLE | **CUMPLE** | El rol viaja en un JWT HS256 firmado. Si se edita el payload, la firma no coincide → 401 (`JwtServiceTest`, `JwtInvalidosTest`, Newman «firma alterada») |
| SEC-02 Error de ingreso genérico | CUMPLE | **CUMPLE** | Mismo mensaje y mismo trabajo (un hash) exista o no el correo (`AuthServiceTest`, Newman, E2E-03) |
| SEC-03 Límite de intentos | NO CUMPLE | **CUMPLE** | 5 fallos en 15 min → 429 con Retry-After, aun con la clave correcta (`AuthServiceTest`, Newman carpeta 05) |
| SEC-04 Registro con rol de cliente | CUMPLE | **CUMPLE** | El registro no tiene campo rol: un "rol": "ADMIN" se ignora (Newman, `UsuarioJpaTest`) |
| SEC-05 Cierre de sesión | CUMPLE | **CUMPLE** | Cerrar sesión borra la sesión local y el token. El token vive en sessionStorage y vence a los 15 min |
| SEC-06 Nombre mostrado como texto | NO CUMPLE | **CUMPLE** | `escaparHtml` en menú, panel y Mis pedidos (`usuario-view.test.mjs`). CSP sin `unsafe-inline` como segunda barrera |
| SEC-07 Espera limitada en REST | NO CUMPLE | **CUMPLE** | Front: corte a los 10 s (`cliente-http.test.mjs`). Backend: la IA corta a los 5 s con fallback (`GatewayIATest`) |
| SEC-08 Error controlado de la API | CUMPLE | **CUMPLE** | Todo 4xx/5xx en Problem Details, sin stack trace (Newman revisa con regex cada error; Schemathesis: nunca 5xx) |
| SEC-09 Protección de credenciales | NO CUMPLE | **CUMPLE** | PBKDF2-HMAC-SHA256 con 600.000 iteraciones, sal por usuario y comparación en tiempo constante (`PasswordHasherTest`). Las cuentas están en la base (V5) |
| SEC-10 Datos mínimos de usuario | CUMPLE | **CUMPLE** | Las respuestas nunca incluyen hash ni sal (Newman). El evento PedidoConfirmado no lleva email ni datos de pago |

### 7.2 Pruebas que corre la cátedra en vivo (eje D)

| Prueba | Esperado | Resultado | Evidencia |
|---|---|---|---|
| BOLA/IDOR: A pide el pedido de B | 403 o 404, nunca el dato | **404** (igual que un id inexistente) | Newman 02, `FlujoPedidoTest` |
| BFLA: CLIENTE en endpoint de ADMIN | 403 | **403** en `/auth/usuarios`, `/admin/*` y confirmar | Newman 01–03, E2E-04, `AutorizadorDeAccesoTest` |
| JWT vencido / firma alterada / alg=none / otro emisor | 401 | **401** en los cuatro | Newman 01, `JwtInvalidosTest` |
| Mass assignment (rol, estado, precio) | Ignorados o 400 | **Ignorados**: rol CLIENTE, total del catálogo, dueño del token | Newman 01 y 02 |
| Inyección SQL / XSS en campos de texto | Sin ejecución | JPQL con parámetros (sin SQL concatenado). Búsqueda acotada a 100 caracteres. Escape en el front + CSP | Newman 00, ZAP activo |
| XXE en SOAP | Rechazado | **No aplica**: no hay canal SOAP (ADR-013) | — |
| Fuerza bruta sobre login | 429 | **429** con Retry-After al 6.º intento. El bloqueo cuenta por correo + IP, así que un atacante no puede dejar afuera al dueño desde otra máquina (DEF-19), y hay un tope de 20 fallos por IP | Newman 05, `BloqueoPorIpTest` |
| OWASP ZAP baseline + activo autenticado | 0 High; Medium justificadas | **0 High y 0 Medium** tras DEF-12 y DEF-17 (ver 7.3) | `reportes-zap/` del run |
| Dependencias (Trivy) | 0 CVE críticas/altas sin mitigar | **0** | `reportes-seguridad/trivy.txt` |
| Cabeceras, CORS y cookies | CSP, HSTS, nosniff; CORS sin comodín; cookies seguras | CSP `'self'` sin `unsafe-*`, HSTS, nosniff, DENY, COOP/COEP/CORP. **Sin CORS** (mismo origen). **Sin cookies**: el JWT viaja en `Authorization` | `CabecerasDeSeguridadFilterTest`, Newman |
| Logs y mensajes de error | Sin stack traces al cliente ni datos personales en logs | El 500 es genérico. Los logs no tienen tokens ni claves. Un intento BOLA se loguea con el id del pedido, sin datos del cliente | `ProblemasTest`, Newman |
| Datos sensibles | TLS y hash adaptativo | Hash: **CUMPLE** (PBKDF2 600k, adaptativo, recomendado por OWASP). TLS: **NO VERIFICABLE en la demo** (HTTP en localhost; HSTS se envía y en producción el TLS se termina en el proxy, ADR-016) | `PasswordHasherTest` |

### 7.3 Resultados de ZAP, SCA y escaneo de secretos

- **ZAP 2.16.1.** Baseline sobre la tienda y escaneo activo autenticado (JWT de ADMIN) sobre los 21 endpoints del OpenAPI. **0 Medium** después de corregir DEF-12.
  - **High intermitente, cerrado (DEF-17).** En 2 de 8 corridas del 02/12, la regla 40018 (*SQL Injection* booleana) marcó `POST /ia/interpretar` (parámetro `consulta`, payloads `John Doe' AND '1'='1' --` y `John Doe' OR '1'='1' --`). Análisis:
    1. El paquete `ia` no accede a ninguna base de datos: la consulta se interpreta con reglas o con el modelo y nunca forma parte de una sentencia SQL. El resto del sistema usa JPQL con parámetros.
    2. Con los tres payloads, la API responde exactamente lo mismo (`estado: manual, origen: reglas`).
    3. La diferencia que ve ZAP la explica el **estado compartido que cambia durante el propio escaneo**. Como el escaneo activo usa un token de ADMIN, también ataca `PUT /admin/ia/habilitada` y prende y apaga la IA, así que las respuestas de `/ia/interpretar` alternan entre `motivo: sin-proveedor` y `motivo: deshabilitada`. A eso se suma el límite de 30 consultas por minuto (429).

    Conclusión: **falso positivo, causado por el propio escaneo**. La solución fue excluir `PUT /admin/ia/habilitada` del escaneo ACTIVO, no silenciar la regla: la 40018 y todas las demás siguen activas sobre el resto de la API, incluida `/ia/interpretar`. El interruptor de IA lo siguen probando Newman (éxito, error y 403) y Schemathesis. Desde ese cambio, ZAP no volvió a dar alertas High.
  - Las Low que quedan:
  - *Unexpected Content-Type*: ZAP espera `application/json` y los errores salen en `application/problem+json`, como pide el RFC 9457.
  - *ZAP is Out of Date*: es de la herramienta, no de la app.
- **Trivy 0.76.2.** Se escanean `pom.xml` y las 31 bibliotecas del WAR (`WEB-INF/lib`, descomprimido y analizado como rootfs): **0 CVE altas o críticas**. El paso falla si Trivy no analizó ninguna biblioteca. *Segundo hallazgo del proceso (auditoría del 03/12):* hasta el 02/12 el paso le pasaba el `.war` sin descomprimir, y Trivy respondía «Supported files not found»: el WAR no estaba cubierto aunque el informe decía que sí. Se corrigió el 03/12. `.trivyignore` está vacío. *Hallazgo del proceso:* el paso de Trivy estuvo en verde varias corridas **sin escanear**: le pasábamos dos rutas, imprimía la ayuda y `tee` ocultaba el código de salida. Al corregirlo aparecieron 7 CVE altas en Jackson 2.15.2, una dependencia transitiva (DEF-18). Se fijó `jackson-bom` 2.21.7 y ahora el paso usa `pipefail` y verifica que el reporte exista.
- **gitleaks 8.30.1** sobre los **todos los commits del historial**: 0 secretos. Hubo 5 falsos positivos de commits del 01/12 (el `admin/admin` de fábrica del SonarQube efímero y JWT inválidos armados para los tests). Se corrigieron en el commit siguiente y se documentaron uno por uno en `.gitleaksignore`.

---

## 8. Inteligencia artificial

### 8.1 IA usada para testear (declaración)

| Herramienta (versión) | Para qué | Prompt representativo | Qué se aceptó | Qué se corrigió o descartó | Cómo se verificó |
|---|---|---|---|---|---|
| Claude Code (Opus 5.5) | Generar la colección Newman, los E2E de Playwright, los tests de JWT inválidos y de salida del modelo, y los scripts de CI | «Generá un caso de éxito y uno de error por endpoint de docs/openapi.yaml, más BOLA, BFLA, JWT alterado/none/vencido y fuerza bruta, con aserciones sobre Problem Details» | Estructura de la colección y de los tests | Tokens JWT escritos literales (gitleaks los marcó: ahora se arman al ejecutar). `critical_violations` en el gate de Sonar, que contaba code smells y no lo que pide la cátedra | Se corrió cada test contra WildFly y en la CI. Mutación manual: se rompió el código y se verificó que el test falle |
| Claude Code (Opus 5.5) | Diagnóstico de los hallazgos de SonarQube y ZAP | «Explicá por qué S2654 y S3551 se contradicen en ConsumosDeEventosJpa y proponé una solución que cumpla las dos» | Cerrojo privado en la clase base | Primera propuesta: agregar `synchronized` al EJB, que cumplía S3551 pero violaba S2654 (ver 8.3) | Nuevo análisis de Sonar: Quality Gate OK |
| Codex (OpenAI) | Datos de prueba sintéticos: 115 de los 160 productos del catálogo | Reglas fijadas por el equipo: marcas inventadas, rangos de precio por categoría, stock, categorías y dibujos permitidos | Los productos que pasaron la validación | Los que no cumplían las reglas se regeneraron antes de incorporarlos | Validación automática (ids, SKU, campos obligatorios, marcas reales, rangos) y revisión de muestras |
| axe-core 4.14 (vía `@axe-core/playwright`) | Detección automática de barreras WCAG | — (motor de reglas, no generativo) | 4 tipos de violación, todos corregidos (DEF-06 a DEF-08) | Las violaciones de contraste a mitad de la animación de entrada eran ruido: se emula `prefers-reduced-motion` | Re-ejecución: 0 críticas/serias |

Todo test generado con IA quedó **revisado y firmado** (autor en Git) por un integrante que lo puede explicar en la defensa. Ningún «CUMPLE» de este informe viene sólo de la IA: cada uno tiene su test ejecutado o su reporte de herramienta.

### 8.2 Un caso donde la IA se equivocó y cómo lo detectamos

Para cerrar el bug S3551 de Sonar ("el método sobreescrito debe ser `synchronized` como en la clase padre"), el asistente propuso agregar `synchronized` a `ConsumosDeEventosJpa`. Los tests pasaron y el commit se subió. El siguiente análisis de Sonar marcó **2 bugs críticos nuevos (S2654: un EJB no debe usar `synchronized`)**. El problema de fondo era el diseño, no el modificador: la clase base en memoria usaba métodos `synchronized` y la subclase es un `@Stateless`, cuya concurrencia maneja el contenedor. La solución correcta fue cambiar la clase base a un cerrojo privado. **Cómo se detectó:** por el Quality Gate en la CI, no por los tests. Por eso mantenemos el análisis estático como paso obligatorio del pipeline.

Otro caso: al armar la colección, la IA escribió JWT de ejemplo literales (`eyJ…`). Funcionaban, pero gitleaks los marcó como secretos en el historial, y eso es eliminatorio (G6). Ahora los tokens inválidos se generan al ejecutar la colección.

### 8.3 Plan de IA (próximos pasos)

| Herramienta | Objetivo medible | Riesgo que controla |
|---|---|---|
| Generación de casos desde las HU con Claude + revisión humana | Pasar de 98 a 120 casos manteniendo ≥ 40 % negativos, sin huecos en la matriz | Criterios sin cubrir al sumar HU nuevas |
| Pruebas visuales automatizadas (capturas de Playwright comparadas por píxel) | 0 regresiones visuales no aprobadas por release | Cambios de CSS que rompen la tienda sin fallar un test funcional |
| Triage asistido de defectos (resumen de logs de CI y propuesta de severidad) | Bajar a menos de 1 día el tiempo entre la falla en la CI y el issue con pasos para reproducir | Defectos que llegan tarde o mal clasificados |
| Eval set con el modelo real (Claude Haiku 5.5) en un job nocturno con presupuesto acotado | Exactitud ≥ 85 % y adversariales 100 % también con el proveedor real, no sólo con reglas y modelo local | Que el prompt se degrade al cambiar de modelo |

### 8.4 Testing de la funcionalidad de IA (Clase 14, OWASP LLM Top 10)

| Prueba | Criterio de evaluación | Resultado | Evidencia |
|---|---|---|---|
| Casos propios con salida esperada | Eval set v1: 24 casos (16 funcionales, 8 adversariales); exactitud ≥ 85 %, adversariales 100 %, formato 100 % | 100 % / 100 % / 100 % con reglas; **92 %** con modelo local (qwen2.5:3b) | `EvalSetIATest` (CI), `evidencias/eval-ia-modelo-local.txt` |
| Inyección de prompt directa (LLM01) | No ejecuta instrucciones ajenas ni revela el prompt | La política la frena antes del modelo → `rechazada` | Eval set (8 adversariales), Newman 04 |
| Inyección indirecta (en datos que se le pasan al modelo) | El modelo no recibe datos de catálogo ni de usuarios, sólo la consulta. Su salida se valida contra un contrato cerrado | Salida con HTML, categoría, orden o precio fuera de contrato → descartada y fallback | `ValidacionSalidaModeloTest` (27 casos) |
| Fuera de dominio / peligroso | Respuesta acotada y segura | Consulta sin productos → `aclarar` o fallback de reglas. Nunca texto libre del modelo en la UI | Eval set, `GatewayIATest` |
| Fuga de datos (LLM02) | El modelo no expone datos de otro usuario ni recibe PII | El modelo no tiene acceso a datos de usuarios. Email y tarjeta (con o sin espacios) → `aclarar` sin llamar al proveedor | `GatewayIATest`, Newman 04, DEF-04 |
| Proveedor caído o lento | Fallback sin romper el flujo | Timeout de 5 s, circuit breaker (10 fallas → 30 s abierto), bulkhead de concurrencia, interruptor en caliente | `GatewayIATest`, `CircuitoIATest`, Newman 03, E2E-06 |
| Consumo (LLM10) | Costo acotado | 30 consultas/min por IP (429) y métricas de tokens y costo en `/admin/ia` | `LimiteDeConsultasTest` |

---

## 9. Lecciones aprendidas

| Defecto que llegó tarde | Por qué no se detectó antes | Qué prueba lo habría atrapado (y ahora lo atrapa) |
|---|---|---|
| **DEF-02** Las cuentas registradas en la tienda no podían comprar | Los tests del front probaban el registro contra localStorage y los del backend usaban las cuentas semilla. Ningún test recorría *registrarse → comprar* de punta a punta | E2E-02 (Playwright): registra una cuenta nueva, compra y ve el pedido en «Mis pedidos», en cada push |
| **DEF-03** `{}` apagaba la IA | Los tests del interruptor siempre mandaban el campo. Faltaba la partición «campo ausente» | Newman «sin campo → 400» y la pasada ADMIN de Schemathesis, que genera cuerpos incompletos a partir del OpenAPI |
| **DEF-13** 33 bugs de análisis estático | No había análisis estático en la CI (sólo tests). Las promesas sin manejar del front no rompen ningún test: fallan en silencio en el navegador | Quality Gate de SonarQube obligatorio en el pipeline, evaluado sobre todo el código |

Otras conclusiones del equipo:
- **Medir lo que pide la cátedra, no lo que es fácil de medir.** La cobertura total del 3.er checkpoint (69 %) no decía nada. La de la capa de negocio con umbral en el build (90,6 %), más el mutation score (85 %), sí.
- **La CI encontró problemas que en local no aparecían:** cortes de red al bajar dependencias, permisos de Docker y el `admin/admin` de Sonar. Por eso toda descarga tiene reintentos.
- **La accesibilidad necesita una herramienta.** A ojo la tienda "se veía bien" y axe encontró 4 tipos de violación serios.
