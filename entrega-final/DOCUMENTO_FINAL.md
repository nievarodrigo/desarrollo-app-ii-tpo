# GOMARKET · Documento final consolidado

**Grupo 5** · Rodrigo Nieva · Folco Suarez · Iván Karkoszka · Tomás Ruzak · Nicolás Massimino
Desarrollo de Aplicaciones II (3.4.218) · Comisión Viernes TM · 2.º cuatrimestre 2026 · Entrega final (04/12/2026)
Repositorio: `github.com/nievarodrigo/desarrollo-app-ii-tpo` · tag `v1.0-final` · arranque: `./scripts/levantar.sh`

---

## 1. Resumen

GOMARKET es un e-commerce construido con **Jakarta EE 10 sobre WildFly 41**. Un cliente busca productos (también en lenguaje natural, con un gateway de IA), arma el carrito, se registra y compra; un administrador confirma pedidos, opera la mensajería y puede apagar la IA en caliente. El sistema es un **monolito modular por componentes**: un único WAR con componentes de negocio bien delimitados, cada uno con su arquitectura en capas, que se integran en forma síncrona (REST/JSON) y asincrónica (JMS: una cola punto a punto y un tópico pub/sub).

Lo que distingue a esta entrega:

- **Integración resiliente de punta a punta.** Una compra no se pierde ni se duplica aunque se caigan la red, el broker o el proveedor de IA. Se combinan Idempotency-Key, Transactional Outbox, consumidor idempotente, DLQ con reproceso, timeout de 5 s, circuit breaker y fallback. Lo prueba un script automático que hace `kill -9` del servidor con mensajes en la cola.
- **Calidad medida y exigida por el pipeline.** 310 tests de backend y 110 de front; cobertura de negocio de 90,6 % de líneas y 80,4 % de ramas; mutation score de 85 %; 75 requests de API; 957 casos de contrato; 6 E2E; accesibilidad WCAG 2.2 AA; carga con p95 de 7,1 ms; ZAP, Trivy, gitleaks y el Quality Gate de SonarQube. Corren 7 jobs en paralelo en unos 5,5 minutos.
- **Reproducible desde cero.** Un comando levanta app, base y broker en una máquina limpia: medido en 136 s. También funciona con `docker compose up`.

---

## 2. Dominio y alcance

Dominio propio aprobado al inicio del cuatrimestre: un **e-commerce de tecnología, audio, hogar, oficina y deportes** (160 productos semilla en 5 categorías).

| Actor | Qué hace |
|---|---|
| Visitante | Busca, filtra y ordena; busca en lenguaje natural; arma el carrito |
| Cliente | Se registra, ingresa, compra, consulta y cancela sus pedidos, ve «Mis pedidos» |
| Administrador | Confirma pedidos, ve las cuentas, opera la DLQ (ver y reprocesar), ve qué recibió cada suscriptor del tópico y apaga o prende la IA |
| Proveedor de IA (externo) | Interpreta la consulta en lenguaje natural (Claude Haiku 5.5 en producción; Ollama + qwen2.5:3b en local) |
| Áreas internas (suscriptores) | Notificaciones, auditoría y estadísticas reaccionan a cada pedido confirmado |

**Historias de usuario** (detalle en Gherkin en el informe de testing): HU01 buscar (Must), HU02 comprar con el total del servidor (Must), HU03 consultar el pedido (Should), HU04 IA (Could), HU05 reintentar sin duplicar (Must), HU06 confirmar sin pisar cambios (Should), HU07 operar mensajería e IA (Should), HU08 cuentas (Must), HU09 mis pedidos (Should).

**Fuera de alcance, acordado:** SOAP (no hay un sistema legado real que lo exponga; la rúbrica del docente lo marca "si aplica" (S1); descartado por escrito en ADR-009/013), pasarela de pago, PostgreSQL (preparado, no ejecutado: ADR-014) y app móvil.

---

## 3. Arquitectura

### 3.1 Vista general

```
                    Navegador (SPA en JS, módulos ES: componentes Catálogo, Carrito, Usuario en 3 capas)
                                  │  HTTPS/HTTP · JSON · JWT en Authorization
┌─────────────────────────────────▼──────────────────────────────────────────────────────────────┐
│ WildFly 41 · ecommerce.war                                                                     │
│  Presentación   CabecerasDeSeguridadFilter → AutenticacionFilter (JWT + @RolesAllowed)          │
│                 Recursos JAX-RS /api/v1: Producto, Categoria, Auth, Pedido, IA, Admin*, Salud   │
│                 ExceptionMappers → Problem Details (RFC 9457)                                   │
│  Negocio        CatalogoService · PedidoService (@Transactional) · AuthService · GatewayIA       │
│                 IdempotenciaPedidos · ReprocesoDlq · patrón State (EstadosPedido)                │
│  Datos          Repositories (puertos) → PedidoJpa, UsuarioJpa, OutboxPedidos, RegistroDeMensajes│
│                 CatalogoEnMemoria (JSON semilla) · Flyway V1–V7 · datasource GomarketDS (H2)     │
│  Mensajería     ProcesarPedidoQueue ──► ProcesarPedidoMDB            (punto a punto)              │
│  (Artemis)      PedidoConfirmadoTopic ─► NotificacionMDB · AuditoriaMDB · EstadisticasMDB (pub/sub)│
│                 ProcesarPedidoDLQ ─────► MensajesMuertosMDB → buzón → reproceso (ADMIN)          │
│                 RelayOutbox (@Singleton, cada 5 s) + PublicacionInmediata (AFTER_SUCCESS)         │
└──────────────────────────────┬─────────────────────────────────────────────────────────────────┘
                               │ REST/JSON con timeout 5 s · circuit breaker · bulkhead · fallback
                     Proveedor de IA (Claude Haiku / Ollama) — opcional: sin él responde el fallback de reglas
```

### 3.2 Componentes de negocio (mínimo 6) e interfaces

| # | Componente | Interfaz (contrato) | Responsabilidad | Estado |
|---|---|---|---|---|
| 1 | **Catálogo** | `CatalogoService` · `GET /productos`, `/productos/{id}`, `/productos/facetas`, `/categorias` | Búsqueda sin acentos, filtros, orden (Strategy), facetas | Stateless (lee un catálogo inmutable) |
| 2 | **Pedido** | `PedidoService` · `POST/GET /pedidos`, `/pedidos/{id}`, `/cancelar`, `/confirmar` | Valida y recalcula el total, **reserva el stock** (UPDATE condicional atómico, devuelto al cancelar), aplica el State, registra en el outbox | Stateless (el estado vive en la base) |
| 3 | **Cuentas y seguridad** | `AuthService`, `JwtService`, `AutorizadorDeAcceso` · `/auth/*` | Registro (siempre CLIENTE), ingreso con JWT de 15 min, bloqueo por intentos, roles | Stateless (cuentas en la base); el contador de intentos es estado en memoria por diseño |
| 4 | **Procesamiento asincrónico** | `PublicadorPedidos` (puerto) · cola `ProcesarPedidoQueue` | Procesa cada pedido fuera del request, consumidor idempotente | Stateless (MDB) |
| 5 | **Eventos de negocio** | `PublicadorDeEventos` (puerto) · tópico `PedidoConfirmadoTopic` | Avisa la confirmación a notificaciones, auditoría y estadísticas (suscriptores durables) | Stateless; efectos persistidos (inbox) |
| 6 | **IA (gateway)** | `GatewayIA` (Facade) + `ModeloIA` (Adapter) · `POST /ia/interpretar` | Política de entrada, llamada acotada al modelo, validación de la salida, fallback | Stateful en memoria: circuito, métricas y cupos (configuración operativa, no datos de cliente) |
| 7 | **Operación** | `MensajeriaResource`, `IAAdminResource`, `EventosResource` · `/admin/*` | DLQ (ver y reprocesar), reenvío, interruptor de IA, resumen de eventos | Stateless |
| 8 | **Carrito (front)** | `carrito-service.js` | Ítems, topes de stock, total, persistencia local | **Stateful** (sesión del cliente en el navegador) |

**Stateful vs. stateless.** La clasificación describe el estado *de negocio* que conserva cada componente, no la anotación. `PedidoService` es `@ApplicationScoped` pero stateless: no guarda nada del cliente entre llamadas. El carrito es el componente stateful por excelencia: conserva la sesión de compra del cliente y la recupera si recarga la página. El broker y la base son stateful por naturaleza, y su estado es durable (journal de Artemis y H2 en archivo). El contenedor gestiona el ciclo de vida con `@PostConstruct` (`JwtService.iniciar`, `SemillaDeCuentas`, `Migraciones`), `@Startup` y `@Singleton` (migraciones, semilla y relay del outbox).

### 3.3 Capas dentro de cada componente

Cada componente separa **presentación** (recursos JAX-RS, DTO y mappers de error), **negocio** (servicios y dominio, sin JAX-RS ni JPA) y **datos** (repositorios detrás de un puerto). Los servicios dependen de interfaces (`PedidoRepository`, `UsuarioRepository`, `PublicadorPedidos`, `PublicadorDeEventos`, `ModeloIA`) y no de JPA, JMS ni HTTP (ADR-010). Gracias a eso, 291 tests corren sin servidor y la misma lógica se usa con JPA en WildFly o en memoria en los tests. El front replica la misma división en cada componente (`datos/`, `negocio/`, `presentacion/`).

---

## 4. Decisiones de diseño (ADR)

| ADR | Decisión | Alternativa descartada |
|---|---|---|
| 001 | State para los estados del pedido (objetos inmutables compartidos) | `switch` sobre un enum disperso en el servicio |
| 002 | Experto en información: el carrito calcula su propio total | Cálculo en la vista |
| 003 | Strategy para el ordenamiento del catálogo | Condicionales por criterio |
| 004 | Adapter del catálogo remoto en el front (misma interfaz local y remota) | Dos versiones de la UI |
| 005 | Facade + Adapter para la IA | Llamar al SDK desde el recurso REST |
| 006 | La IA sugiere filtros; el cliente los ve y los quita (humano en el circuito) | Que la IA devuelva productos directamente |
| 007 | Outbox e inbox para efectos idempotentes | Publicar JMS dentro de la transacción (2PC) |
| 008 | JWT HS256 y control de acceso por rol en el servidor | Rol guardado en el navegador |
| 009 / 013 | REST/JSON en toda la integración; SOAP descartado; versión en la URI (`/api/v1`) | SOAP simulado sin consumidor real |
| 010 | Puertos para repositorio y mensajería (inversión de dependencias) | Servicios acoplados a JPA/JMS |
| 011 | Resiliencia REST y JMS: Idempotency-Key, ETag, Problem Details, reintentos y DLQ | Reintentos sin clave (duplicados) |
| 012 | Gateway de IA con timeout, circuit breaker, bulkhead y fallback; Claude Haiku por costo y latencia | Modelo grande sin presupuesto de tiempo |
| 014 | JPA + Flyway + outbox/inbox transaccionales (H2, preparado para PostgreSQL) | DDL generado por Hibernate |
| 015 | Arranque con un comando (descarga JDK y WildFly si faltan) + Docker opcional | Exigir Docker a todo el equipo |
| 016 | Endurecimiento final: BOLA → 404, JWT 15 min, CSP sin `unsafe-*`, fuentes propias, timeout del front | Dejar 403 (revela que el id existe) |

---

## 5. Patrones aplicados y por qué

| Patrón | Dónde | Qué problema resuelve en GOMARKET |
|---|---|---|
| **State** | `EstadosPedido`, `Pedido.transicionar` | 7 estados y 7 eventos. Cada estado decide qué acepta, y toda transición inválida da 409. La matriz completa de 49 pares está probada |
| **Facade** | `GatewayIA` | Un único punto con política, timeout, circuito, métricas y fallback. El recurso REST no sabe qué modelo hay detrás |
| **Adapter** | `ModeloClaude`, `ModeloLocal`; catálogo remoto del front | Cambiar de proveedor (Anthropic ↔ Ollama) o de fuente de catálogo sin tocar la lógica |
| **Strategy** | Orden del catálogo (`CriteriosDeBusqueda.Orden`) | Agregar un criterio sin modificar la búsqueda |
| **Factory** | `ModeloIA.desdeEntorno`; `implementacion()` del catálogo en el front | Elegir la implementación según el entorno, una sola vez |
| **Repository + Data Mapper** | `PedidoJpa`, `UsuarioJpa`, `PedidoMapper` | El dominio no ve entidades JPA. Los tests usan la versión en memoria |
| **Unit of Work** | Transacción JTA de `PedidoService.crear` | Pedido, clave de idempotencia y fila del outbox se guardan juntos o no se guarda ninguno |
| **Transactional Outbox** | `OutboxPedidos`, `PublicacionInmediata`, `RelayOutbox` | Nunca se publica algo que no quedó guardado, y nada guardado deja de publicarse |
| **Idempotent Receiver** | `RegistroDeMensajes`, `ConsumosDeEventos` | El broker reentrega (at-least-once) y el efecto ocurre una sola vez |
| **Idempotency-Key** | `IdempotenciaPedidos` | El cliente reintenta una compra sin duplicarla |
| **Dead Letter Channel** | `ProcesarPedidoDLQ`, `MensajesMuertosMDB`, `ReprocesoDlq` | Un mensaje veneno no bloquea la cola, queda registrado y se puede reprocesar |
| **Publish/Subscribe (Observer)** | `PedidoConfirmadoTopic` con 3 MDB durables | Un evento llega a N áreas sin que el pedido las conozca |
| **Circuit Breaker · Bulkhead · Timeout · Fallback** | `CircuitoIA`, semáforo de `GatewayIA`, presupuesto de 5 s, `InterpreteDeReglas` | Un proveedor de IA caído o lento no degrada la tienda |
| **Feature Flag** | `InterruptorIA` + `PUT /admin/ia/habilitada` | Apagar la IA en caliente sin redeployar |
| **Optimistic Concurrency (ETag)** | `Etags`, `If-Match` en confirmar y cancelar | Un administrador no pisa un cambio que no vio (412) |
| **Observer (front)** | `alCambiarSesion` del componente Usuario | El menú y el carrito reaccionan al ingreso y al egreso |

Evitamos agregar patrones sin un problema que los justifique ("patronitis", Clase 12). Por ejemplo, no hay Abstract Factory ni Visitor, y descartamos un SOAP simulado.

---

## 6. Estrategia de integración

| Integración | Tipo | Por qué ese estilo | Garantías |
|---|---|---|---|
| Front ↔ API (`/api/v1`) | **REST síncrono** | El cliente necesita respuesta inmediata: catálogo, aceptación de la compra, estado | OpenAPI 3.1 validado con Schemathesis; Problem Details; Idempotency-Key; ETag/304/412; versionado en la URI |
| Pedido → procesamiento | **Cola JMS punto a punto** (`ProcesarPedidoQueue`) | Procesar el pedido tiene un único responsable y no tiene por qué bloquear el request (202 Accepted) | Mensajes persistentes; 3 entregas (1 s y 2 s) → DLQ; consumidor idempotente; outbox transaccional |
| Pedido confirmado → áreas | **Tópico JMS pub/sub** (`PedidoConfirmadoTopic`) | El mismo hecho interesa a varias áreas con lógicas distintas | Suscriptores durables; un evento por transición real; idempotencia por suscriptor; misma DLQ |
| Tienda → proveedor de IA | **REST externo** (SDK de Anthropic / HTTP a Ollama) | Partner moderno con API HTTP | Timeout de 5 s, circuit breaker, bulkhead, salida validada y fallback; datos personales nunca salen |

**SOAP.** La consigna pide SOAP "para conexión con un sistema externo legado". GOMARKET no tiene un legado real: el stock vive en la propia base (V6) y todos los consumidores hablan JSON. Lo exploramos en el diseño (un ERP de stock) y lo descartamos por escrito, antes de implementar (ADR-009 y 013). Por eso no aplican los escenarios SOAP y XXE de los criterios de testing.

**Resiliencia demostrada** (`scripts/pruebas/resiliencia.sh`, en cada push): se frena el consumidor, quedan 3 pedidos en la cola y se hace `kill -9` de WildFly, con lo que también cae el Artemis embebido. Al volver, los 3 llegan a PROCESADO sin intervención; el reintento con la misma clave devuelve el mismo pedido; una cuenta registrada antes de la caída sigue ingresando; y un mensaje veneno termina en la DLQ después de 3 entregas.

---

## 7. Seguridad y transacciones declarativas

**Seguridad declarativa.** `@RolesAllowed` en todas las operaciones sensibles, verificado por un filtro JAX-RS que valida el JWT: comprar (CLIENTE), consultar y cancelar (dueño o ADMIN), confirmar (ADMIN), cuentas y todo `/admin/*` (ADMIN). A eso se suma la autorización a nivel de objeto en el servicio: un pedido ajeno responde 404, igual que uno inexistente. Las contraseñas se guardan con PBKDF2-HMAC-SHA256 (600.000 iteraciones y sal por usuario). El login se bloquea a los 5 intentos fallidos en 15 minutos (429). Hay CSP estricta sin terceros, HSTS y `nosniff`; no hay CORS porque front y API están en el mismo origen; las respuestas usan datos mínimos y los errores no filtran stack traces. Se revisaron la matriz SEC de la Clase 11 (10 de 10 cumplen) y el eje D completo (ver el informe de testing, sección 7).

**Transacciones declarativas.** `PedidoService` es `@Transactional` (JTA). La creación del pedido es un flujo de varios pasos dentro de **una** transacción: validar contra el catálogo, recalcular el total, guardar la clave de idempotencia, el pedido y la fila del outbox. Si algo falla, no queda nada. Los repositorios son EJB `@Stateless` con transacciones del contenedor. La entrega del outbox usa `REQUIRES_NEW`, una transacción por fila, para aislar cada intento. Los MDB hacen rollback ante una falla, y así Artemis reentrega y, si sigue fallando, manda el mensaje a la DLQ.

---

## 8. Calidad, DevOps y evidencia

| Aspecto | Resultado | Dónde |
|---|---|---|
| Arranque reproducible (G1) | Un comando, 136 s en una máquina limpia; también `docker compose up` | ADR-015, jobs `sistema` y `docker` |
| Pipeline (G3) | 7 jobs en paralelo, en verde (run 47157859326 del 03/12 sobre el commit 641aa78, el mismo código del tag: 7/7 jobs en 7 min 14 s; máximo 15) | `.github/workflows/ci.yml` |
| Cobertura de negocio | 90,6 % de líneas / 80,4 % de ramas (falla el build si baja de 80/70) | JaCoCo |
| Mutation score | 85 % (umbral 60 %); 8 de 8 mutaciones manuales detectadas | PIT |
| Quality Gate | Aprobado: rating A en confiabilidad y seguridad, 0 vulnerabilidades, 0 % de duplicación | SonarQube |
| API y contrato | 75 requests / 150 aserciones; 957 casos de contrato | Newman, Schemathesis |
| E2E y accesibilidad | 6 escenarios críticos; WCAG 2.2 AA sin violaciones serias a 360/768/1280 px | Playwright + axe |
| Carga | 50 usuarios × 5 min sobre el código final: p95 = 7,1 ms, 0 % de errores | k6 |
| Seguridad | ZAP 0 Medium; Trivy 0 CVE altas o críticas; gitleaks 0 secretos | jobs `zap` y `seguridad` |

Detalle completo: `Clase15_Grupo5_Ecommerce_Testing.pdf` (plan, matriz, 98 casos, ejecución, 21 defectos, seguridad, IA y lecciones).

### 8.1 Checklist de requisitos transversales (sección 6 de la consigna)

| Requisito | Cumplimiento |
|---|---|
| ≥ 6 componentes de negocio con interfaz explícita y documentada | ✅ 8 componentes (sección 3.2); contrato en `docs/openapi.yaml` y puertos Java |
| ≥ 1 stateful y ≥ 1 stateless, justificados | ✅ Carrito, gateway de IA, broker y base (stateful); Pedido, Catálogo, Cuentas y MDB (stateless) |
| Capas presentación/negocio/datos en cada componente | ✅ Sección 3.3 (backend y front) |
| ≥ 3 patrones aplicados y justificados | ✅ 16 patrones (sección 5) |
| ≥ 1 integración SOAP con WSDL | ➖ No aplica, acordado y justificado (ADR-009/013) |
| ≥ 1 integración REST | ✅ API `/api/v1` + proveedor de IA externo |
| ≥ 2 procesos asincrónicos: cola y tópico | ✅ `ProcesarPedidoQueue` y `PedidoConfirmadoTopic` |
| Seguridad declarativa en ≥ 2 operaciones sensibles | ✅ `@RolesAllowed` en comprar, confirmar, cancelar, cuentas y `/admin/*` |
| Transacciones declarativas en un flujo crítico de varios pasos | ✅ `PedidoService.crear` (JTA) + outbox |
| Stack consistente y justificado | ✅ Jakarta EE 10 + WildFly 41 (Java 17) |
| Repositorio con historial incremental | ✅ Desde agosto, con ramas por entrega y PR (#1–#5) |
| Desafíos opcionales | ✅ Resiliencia ante fallas (circuit breaker, DLQ, kill -9); ✅ 16 ADR; ✅ prueba de carga medida |

---

## 9. Aprendizajes del equipo

1. **La resiliencia se diseña en capas, no con un solo mecanismo.** Al principio pensábamos que "mensajes persistentes" alcanzaba. Después vimos que un reintento del cliente duplicaba pedidos (de ahí la Idempotency-Key), que publicar dentro de la transacción podía mandar un mensaje de algo que después hacía rollback (de ahí el outbox) y que el broker entrega *al menos una vez* (de ahí el consumidor idempotente). Cada mecanismo cubre un hueco del anterior.
2. **Los criterios de aceptación medibles cambian cómo se prueba.** Escribir "Entonces recibo 404 y nunca el dato" en vez de "maneja bien los permisos" nos obligó a decidir que un pedido ajeno es indistinguible de uno inexistente, y nos dio el test exacto.
3. **Lo que no está en el pipeline se rompe.** El 2.º parcial salió mal porque el material no estaba entregado ni era verificable. En esta entrega, todo lo que afirmamos lo corre la CI en cada push. Gracias a eso aparecieron problemas que en local no se veían: falsos positivos de secretos, 33 bugs de análisis estático, un límite sin test y cortes de red.
4. **La IA es útil como herramienta, pero necesita una red.** Generó la estructura de muchos tests y scripts. También se equivocó: un modificador `synchronized` que creaba bugs nuevos, tokens literales que gitleaks marcó. Esos errores los atraparon la CI y las revisiones, no la confianza en la herramienta.
5. **Accesibilidad y seguridad necesitan herramientas automáticas.** A ojo la tienda "estaba bien". axe encontró 4 tipos de violación y ZAP, cabeceras faltantes en respuestas que ni mirábamos (la raíz del servidor).

## 10. Trabajo futuro

- PostgreSQL en producción (ADR-014) y un pool de conexiones dimensionado con la prueba de carga.
- Probar el eval set contra Claude Haiku en un job nocturno con presupuesto, además del modelo local.
- Separar Pedido y Catálogo en servicios desplegables por separado *si* la carga lo justifica. Los puertos y la mensajería ya lo permiten, y la prueba de carga (p95 = 7,1 ms) hoy no lo justifica.
- Pruebas visuales automatizadas y Lighthouse en la CI.

## 11. Reflexión: qué decisión de arquitectura cambiaríamos

**Empezaríamos con la base de datos y el outbox desde el primer componente, no en el 3.er checkpoint.** Durante buena parte del cuatrimestre los pedidos, los usuarios y los eventos pendientes vivieron en memoria (`PedidoEnMemoria`, `UsuarioEnMemoria`, `EventosPendientes`). Funcionaba en la demo, pero cada mecanismo de resiliencia tuvo que hacerse dos veces: primero en memoria y después con JPA (rehidratación desde el mensaje, reenvío desde memoria, outbox). El último defecto de cuentas (DEF-15, que se perdían al reiniciar) lo cerramos dos días antes de la entrega por esa misma razón. Con la persistencia transaccional desde el inicio, idempotencia, outbox e inbox habrían nacido juntas, y el `kill -9` habría sido una prueba desde el primer día.

**Lo que repetiríamos:** los puertos (interfaces) entre negocio e infraestructura desde el principio. Gracias a eso pasar de memoria a JPA, o de Claude a un modelo local, no tocó la lógica de negocio ni rompió los tests.

---

## Anexo A · Contrato de la API (resumen)

Base `/ecommerce/api/v1`. Contrato completo en `docs/openapi.yaml` (OpenAPI 3.1), validado en cada push con Schemathesis (957 casos). Todo error sale en `application/problem+json` (RFC 9457).

| Método y ruta | Rol | Códigos | Notas de diseño |
|---|---|---|---|
| `GET /salud` | público | 200 | El front decide si hay backend (modo con servidor o estático) |
| `GET /categorias` · `GET /productos` · `/productos/facetas` · `/productos/{id}` | público | 200, 304, 400, 404 | ETag + If-None-Match; búsqueda ≤ 100 caracteres |
| `POST /auth/registro` | público | 201, 400, 409 | Rol siempre CLIENTE (mass assignment ignorado) |
| `POST /auth/login` | público | 200, 401, 429 | JWT de 15 min; mismo mensaje exista o no el correo; bloqueo a los 5 fallos |
| `GET /auth/yo` · `GET /auth/usuarios` | autenticado · ADMIN | 200, 401, 403 | Las cuentas nunca exponen hash ni sal |
| `POST /pedidos` | CLIENTE | 202, 400, 401, 403, 404, 409, 415, 422 | Idempotency-Key obligatoria; total del servidor; Location + ETag |
| `GET /pedidos` | autenticado | 200, 401 | Mis pedidos (máx. 50), filtrados por dueño en la consulta |
| `GET /pedidos/{id}` | dueño o ADMIN | 200, 304, 401, 404 | Un pedido ajeno es 404 (BOLA) |
| `POST /pedidos/{id}/cancelar` · `/confirmar` | dueño o ADMIN · ADMIN | 200, 403, 404, 409, 412 | State (409) e If-Match (412); confirmar publica un evento por transición real |
| `POST /ia/interpretar` | público | 200, 400, 415, 429 | Nunca falla: si la IA no responde, contesta el fallback de reglas |
| `GET /admin/ia` · `PUT /admin/ia/habilitada` | ADMIN | 200, 400, 403 | Métricas (latencia, tokens, costo) y apagado en caliente |
| `GET /admin/mensajeria/dlq` · `POST /admin/mensajeria/dlq/{id}/reprocesar` · `POST /admin/mensajeria/reenviar` | ADMIN | 200, 403, 404, 409, 422 | DLQ con reproceso; reenvío forzado del outbox |
| `GET /admin/eventos` | ADMIN | 200, 403 | Qué hizo cada suscriptor del tópico |

## Anexo B · Evolución del proyecto y uso de las devoluciones

| Entrega | Qué se presentó | Devolución | Qué cambiamos por ella |
|---|---|---|---|
| Checkpoint 1 | Arquitectura por componentes, stack, primer componente en WildFly con capas | Formativa | Separamos el front en componentes con capas (datos/negocio/presentación), igual que el backend |
| 1.er parcial | 3 componentes, stateful/stateless, patrones (State, Strategy, Adapter), seguridad declarativa | — | — |
| Clase 11 (seguridad) | Matriz SEC-01 a SEC-10 del grupo | 5 de 10 en NO CUMPLE | Pasamos el rol del navegador a un JWT firmado por el servidor (SEC-01), agregamos el bloqueo por intentos (SEC-03) y, en esta entrega, cerramos SEC-06, 07 y 09 |
| Diseño (06/11) | BRD, HU, contratos, diagramas, ADR-001 a 010 | — | Base de las HU y del contrato OpenAPI |
| 2.ª entrega (13/11) | App en vivo y exposición oral | **2 (desaprobada):** repositorio privado (403 para el corrector) y material no entregado en Teams → fallaron E2–E7 | Repositorio público; entrega ordenada en carpetas; **todo lo que afirmamos lo verifica la CI**; declaración de IA; tablero al día |
| 3.er checkpoint (20/11) | Resiliencia REST/JMS, gateway de IA, JPA + outbox, CI, plan de pruebas, manual | Formativa | Cobertura medida sobre la capa de negocio, pruebas de integración automáticas (antes manuales) y cierre de los defectos exploratorios (Mis pedidos, registro contra el servidor) |
| Entrega final (04/12) | Sistema completo con los criterios de testing de la Clase 15 | — | Este documento y el informe de testing |

La 2.ª entrega fue el punto de inflexión. No falló el sistema: falló que nada se podía verificar. A partir de ahí adoptamos una regla que se ve en toda esta entrega: **una afirmación sin un test, un reporte o un comando que la reproduzca no va en el informe**. Gracias a esa regla encontramos, antes que la cátedra, una mutación que ningún test detectaba, un escaneo de dependencias que en realidad no corría y 33 bugs de análisis estático.

## Anexo C · Roles del equipo y reparto de la defensa

Roles acordados por el equipo. El mismo reparto está en la columna «Responsable» de los CSV de casos y defectos y en las tarjetas del Trello. El responsable es el **dueño del área**: verifica sus casos y defectos y conduce ese tema en la defensa. La implementación de buena parte del código y de las correcciones la hizo Rodrigo con Claude Code; queda registrada en los commits y en la declaración de uso de IA.

| Integrante | Área |
|---|---|
| Rodrigo Nieva · **Líder** | Coordinación, arquitectura, pipeline de CI, análisis estático (Sonar, gitleaks, Trivy), gateway de IA, arranque con un comando y Docker |
| Iván Karkoszka · **Back** | API REST de pedidos, patrón State (409), Idempotency-Key, ETag, eventos pub/sub, autenticación JWT, roles y bloqueo por intentos |
| Tomás Ruzak · **Front** | Tienda (catálogo, carrito, usuario, Mis pedidos), cliente HTTP, E2E con Playwright y accesibilidad |
| Folco Suarez · **Datos** | JPA y Data Mapper, migraciones Flyway V1–V7, outbox/inbox, usuarios persistentes y reserva de stock |
| Nicolás Massimino · **QA** | Conduce la prueba: estrategia, métricas, riesgos y defectos; mensajería y resiliencia (DLQ, kill -9), contrato (Schemathesis), carga (k6), ZAP y mutation testing |

Cualquier integrante puede ser interrogado sobre cualquier parte. Este reparto define quién conduce cada tema, no quién lo sabe.
