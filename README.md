# GOMARKET

**E-commerce integrado sobre Jakarta EE 10.** Catálogo con búsqueda en lenguaje natural por IA, carrito, cuentas con JWT y pedidos que viajan por REST y JMS, con resiliencia de punta a punta. Un único WAR desplegable en WildFly.

Trabajo Práctico Integrador de **Desarrollo de Aplicaciones II** · UADE · Comisión Viernes TM · **Grupo 5**: Rodrigo Nieva, Folco Suarez, Iván Karkoszka, Tomás Ruzak y Nicolás Massimino.

```
Java 17 · Jakarta EE 10 · WildFly 41 · JAX-RS · CDI + EJB · JMS (Artemis) · JUnit 5 · GitHub Actions
```

🔗 [Tienda publicada (modo estático, sin backend)](https://landing-ecommerce-tau.vercel.app) · 📄 [Entrega final](entrega-final/LEEME.md) · 🧪 [Informe de testing](entrega-final/Clase15_Grupo5_Ecommerce_Testing.md) · 📐 [Contrato OpenAPI](docs/openapi.yaml)

---

## Qué hace

| | |
|---|---|
| 🔎 **Catálogo** | Búsqueda sin acentos y con todas las palabras, filtros por categoría, stock y precio, 5 órdenes y facetas |
| 🤖 **Búsqueda con IA** | "auriculares baratos hasta 300 mil" se convierte en filtros. Pasa por un **gateway** con timeout de 5 s, circuit breaker y fallback |
| 🛒 **Carrito y compra** | El total lo recalcula el servidor. La compra es **idempotente**: reintentar no la duplica |
| 📨 **Pedidos asíncronos** | REST responde 202 y el pedido se procesa por una **cola JMS**. Al confirmarlo se avisa por un **tópico** a notificaciones, auditoría y estadísticas |
| 🛡️ **Resiliencia** | Idempotency-Key, ETag (304/412), Problem Details, DLQ, consumidores idempotentes y broker caído sin pérdida |
| 💾 **Persistencia** | JPA/Hibernate sobre un datasource de WildFly, migraciones versionadas con Flyway y **Transactional Outbox**: el pedido y su mensaje se guardan en la misma transacción |
| 👤 **Seguridad** | JWT HS256, roles CLIENTE/ADMIN, contraseñas con PBKDF2 y sal, bloqueo por intentos, cada cliente ve sólo sus pedidos |
| ♿ **Interfaz** | Responsive de 320 a 1440 px, 3 temas, contraste AA y navegación por teclado |

---

## Arranque rápido (un solo comando, máquina limpia)

**Requisitos:** `bash`, `curl` y `tar` (Linux o macOS). **No hace falta tener Java, Maven ni WildFly instalados:** si no los encuentra, el script baja un JDK 17 portable y WildFly 41 a `.herramientas/` (dentro del proyecto, ignorado por git). Primera vez: unos 2–5 minutos según la conexión (medido: 136 s).

```bash
git clone https://github.com/nievarodrigo/desarrollo-app-ii-tpo.git
cd desarrollo-app-ii-tpo
./scripts/levantar.sh
```

Abre la tienda en **http://localhost:8080/ecommerce/** (la API en `/ecommerce/api/v1`). Levanta la **app**, la **base** (H2 en archivo, migrada con Flyway) y el **broker** (Artemis embebido, con colas, tópico, reintentos y DLQ). Se baja con `Ctrl+C`.

**Alternativa en cualquier sistema operativo (Windows incluido): Docker**

```bash
docker compose up --build              # misma app y configuración, base y journal en un volumen
docker compose --profile ia up --build # opcional: suma Ollama con un modelo local para la búsqueda con IA
```

**Cuentas de prueba:** `cliente@gomarket.com.ar` / `cliente123` · `admin@gomarket.com.ar` / `admin123`.

**Correr las pruebas** (con el sistema levantado para las de integración):

```bash
./mvnw verify                                   # 310 tests + umbral de cobertura de negocio (80/70)
./mvnw -q org.pitest:pitest-maven:mutationCoverage   # mutation testing (≥ 60 %)
node --test src/test/js/*.test.mjs              # 110 tests del front
cd e2e && npm ci && npx playwright install chromium && npx playwright test && cd ..   # E2E + accesibilidad
e2e/node_modules/.bin/newman run api/GOMARKET.postman_collection.json              # API: 75 requests
./scripts/pruebas/resiliencia.sh                # kill -9 del broker con pedidos en vuelo + DLQ
k6 run carga/carga.js                           # carga: 50 usuarios × 5 min
```

| Variable de entorno | Para qué | Si falta |
|---|---|---|
| `GOMARKET_JWT_SECRET` | Firmar los JWT (32+ caracteres) | Se genera una al azar en `.secretos/` (ignorado por git) |
| `GOMARKET_IA_PROVEEDOR` | `local` usa el modelo local de Ollama (`qwen2.5:3b`, sin costo); `anthropic`, Claude | `anthropic` |
| `ANTHROPIC_API_KEY` | Búsqueda con Claude Haiku | Responde el modo básico por reglas |
| `GOMARKET_IA_MODELO` | Cambiar el modelo | `claude-haiku-5-5` |
| `GOMARKET_IA_HABILITADA` | Apagar la IA (`false`) | Habilitada |

**Sin secretos en el repositorio:** las claves locales se generan en `.secretos/` y las externas van sólo por variable de entorno.

**Sólo el front, sin backend:** `cd src/main/webapp && python3 -m http.server 4321`. Usa el catálogo estático y simula la compra, rotulada como tal.

---

## Arquitectura

Tres capas por componente (las dependencias apuntan hacia adentro) e integraciones detrás de puertos:

```
 Navegador (HTML/CSS/JS por componentes)
      │  REST /ecommerce/api/v1  ·  JWT  ·  Idempotency-Key  ·  ETag
 ┌────▼──────────────────────────────────────────────────────────────┐
 │ PRESENTACIÓN   JAX-RS: ProductoResource, PedidoResource, AuthResource,
 │                IAResource, admin (IA, mensajería, eventos) · ExceptionMappers
 ├───────────────────────────────────────────────────────────────────┤
 │ NEGOCIO        CatalogoService (EJB) · PedidoService (State) ·
 │                AuthService · GatewayIA (Facade) · IdempotenciaPedidos
 ├───────────────────────────────────────────────────────────────────┤
 │ DATOS          PedidoRepository → PedidoJpa (JPA + Flyway, GomarketDS) · outbox / inbox
 │                ProductoRepository, UsuarioRepository (catálogo JSON y usuarios en memoria)
 └──────┬──────────────────────────┬─────────────────────────┬────────┘
        │ JMS punto a punto        │ JMS pub/sub             │ HTTPS (SDK)
 ProcesarPedidoQueue        PedidoConfirmadoTopic      Proveedor de IA
   → ProcesarPedidoMDB        → Notificacion / Auditoria   (Adapter: ModeloClaude)
   → DLQ tras 3 intentos        / Estadisticas MDB (durables)
```

**Integraciones:** REST (síncrona), JMS con cola y tópico (asíncrona) y el modelo de IA detrás de su gateway. **SOAP no aplica**: GOMARKET es un e-commerce y todos sus consumidores hablan JSON ([ADR-013](docs/adr/adr-013.md)).

### Patrones aplicados

| Patrón | Dónde | Por qué |
|---|---|---|
| **State** | `pedido/domain/EstadosPedido` | Cada estado decide sus transiciones; una inválida es un 409 |
| **Facade + Adapter** | `GatewayIA` + `ModeloIA`/`ModeloClaude` | El negocio nunca llama al SDK; cambiar de proveedor es un adapter nuevo |
| **Strategy / Adapter (front)** | Orden del catálogo; `CatalogoServiceRemoto` vs `Local` | El mismo front funciona con o sin backend |
| **Observer / Pub-Sub** | `PedidoConfirmadoTopic` | Varios módulos reaccionan al mismo evento sin conocerse |
| **Idempotent Receiver** | `ProcesarPedidoMDB`, suscriptores, `IdempotenciaPedidos` | JMS entrega "al menos una vez" y el cliente puede reintentar |
| **Resiliencia** | Timeout 5 s, circuit breaker, bulkhead, fallback, DLQ, reenvío | Ningún fallo externo deja al usuario sin respuesta ni pierde una compra |
| **Repository / Data Mapper / Unit of Work** | `PedidoJpa`, `PedidoMapper`, `EntityManager` | La base se cambia sin tocar el negocio; la API expone DTOs, nunca entidades |
| **Transactional Outbox** | `OutboxPedidos`, `PublicacionInmediata`, `RelayOutbox` | Guardar y publicar en la misma transacción: nunca "guardé pero no publiqué" |
| **Puertos (DIP)** | `PedidoRepository`, `PublicadorPedidos`, `PublicadorDeEventos` | El negocio no depende de la base ni de JMS |

Cada decisión está registrada en [`docs/adr/`](docs/adr/) (ADR-001 a ADR-016).

### Estructura

```text
src/main/java/ar/edu/desarrolloappii/ecommerce/
├── config/          JaxRsActivator (/api/v1), SaludResource, CabecerasDeSeguridadFilter (CSP, HSTS…)
├── catalogo/        controller · service · repository · domain
├── pedido/          controller · service (MDB, publicadores, reenvío, idempotencia) · repository · domain (State, eventos)
├── seguridad/       JWT, roles, hash de contraseñas, límite de intentos, cuentas en la base (UsuarioJpa)
├── ia/              GatewayIA, CircuitoIA, ModeloClaude, InterpreteDeReglas, métricas, apagado
└── shared/          DTO, Problem Details, ETag
src/main/resources/ia/      prompts versionados (busqueda-v1, v2 y v3, la vigente)
src/main/resources/db/      migraciones Flyway (V1 pedidos, V2 idempotencia e inbox, V3 outbox, V4 mis pedidos, V5 usuarios)
src/main/webapp/            la tienda (componentes catalogo, carrito, usuario en capas)
src/test/                   JUnit 5 (+ eval set de IA) y node --test
e2e/                        Playwright (6 escenarios críticos) + axe (accesibilidad)
api/                        colección Newman (generada por api/generar_coleccion.py)
carga/                      prueba de carga k6
scripts/                    levantar.sh (un comando), datasource/mensajeria/seguridad.cli, pruebas/ (contrato, resiliencia, ZAP), ci/
Dockerfile · compose.yaml   alternativa de arranque con Docker
docs/                       adr/, openapi.yaml, ia/FICHA_IA.md
entrega-final/              informe de testing, documento final, manual, declaración de IA, Jira (CSV), evidencias y PDF
entrega-3/                  documentos, evidencias, capturas, PDF y presentación del 3.er checkpoint
```

---

## API

Base: **`/ecommerce/api/v1`** · contrato completo en [`docs/openapi.yaml`](docs/openapi.yaml) · colección Postman/Newman: [`api/GOMARKET.postman_collection.json`](api/GOMARKET.postman_collection.json) (todos los endpoints con éxito y error).

| Método y ruta | Quién | Notas |
|---|---|---|
| `GET /salud` | público | Health check |
| `POST /auth/login` · `POST /auth/registro` · `GET /auth/yo` | público / autenticado | JWT de 15 min; 429 tras 5 intentos fallidos; el registro siempre crea CLIENTE |
| `GET /auth/usuarios` | ADMIN | Cuentas (sin hashes) |
| `GET /categorias` · `GET /productos` · `/productos/facetas` · `/productos/{id}` | público | ETag + 304 |
| `POST /pedidos` | CLIENTE | **Idempotency-Key obligatoria**; 202 + Location; 422 si se reusa la clave con otro cuerpo |
| `GET /pedidos` | autenticado | **Mis pedidos**: sólo los del token, máx. 50 |
| `GET /pedidos/{id}` | dueño o ADMIN | ETag + 304; un pedido ajeno responde **404** (como uno inexistente) |
| `POST /pedidos/{id}/cancelar` · `/confirmar` | dueño o ADMIN / ADMIN | `If-Match` opcional → 412; transición inválida → 409 |
| `POST /ia/interpretar` | público (30/min por IP) | Filtros sugeridos; nunca falla: si la IA no responde, contesta el fallback |
| `GET /admin/ia` · `PUT /admin/ia/habilitada` | ADMIN | Métricas y apagado en caliente de la IA |
| `GET /admin/mensajeria/dlq` · `POST /admin/mensajeria/dlq/{id}/reprocesar` · `POST /admin/mensajeria/reenviar` | ADMIN | Mensajes muertos, reproceso y reenvío forzado |
| `GET /admin/eventos` | ADMIN | Qué recibió cada suscriptor del tópico |

**Todo error** sale en `application/problem+json` (RFC 9457), sin stack traces ni detalles internos.

---

## Calidad

Todo esto corre en la CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) en cada push: 7 jobs en paralelo, 7 min 14 s (run 47157859326 del 03/12 sobre el commit 641aa78, el mismo código del tag).

| | |
|---|---|
| **Tests** | 310 JUnit (negocio, State con la matriz completa, idempotencia, JWT inválidos, gateway de IA, adaptadores JMS, JPA con H2 y migraciones reales, valores límite) + 110 del front |
| **Cobertura de negocio** | 90,6 % de líneas y 80,4 % de ramas en `*.domain` + `*.service` — el build falla si baja de 80 / 70 |
| **Mutation testing** | PIT: 85 % (umbral 60 %) |
| **Análisis estático** | SonarQube con el Quality Gate de la cátedra: rating A en confiabilidad y seguridad, 0 vulnerabilidades, 0 % de duplicación |
| **API y contrato** | Newman: 75 requests / 150 aserciones · Schemathesis: 957 casos contra el OpenAPI |
| **E2E y accesibilidad** | Playwright: 6 escenarios críticos · axe: WCAG 2.2 AA a 360/768/1280 px |
| **Resiliencia** | `scripts/pruebas/resiliencia.sh`: kill -9 con mensajes en la cola, sin pérdidas ni duplicados; mensaje veneno → DLQ |
| **Carga** | k6, 50 usuarios × 5 min sobre el código final: p95 = 7,1 ms, 0 % de errores (59.150 requests) |
| **Seguridad** | OWASP ZAP (baseline + activo autenticado), Trivy (dependencias), gitleaks (todo el historial) |
| **Arranque** | El job `sistema` levanta todo con `./scripts/levantar.sh` en un runner sin WildFly y sin `setup-java` (la imagen de GitHub trae Java 25, que el script detecta y usa); el job `docker`, con `docker compose` |

Detalle: [informe de testing](entrega-final/Clase15_Grupo5_Ecommerce_Testing.md) (plan, matriz, 98 casos, ejecución, defectos, seguridad, IA).

---

## Límites conocidos

- **Base local:** H2 en archivo dentro de WildFly. Pasar a PostgreSQL requiere su driver y el módulo de Flyway correspondiente (ADR-014).
- **IA:** verificada con un modelo real local (Ollama, `qwen2.5:3b`; eval set 92 %). Falta correrla contra Claude Haiku, que requiere `ANTHROPIC_API_KEY`.
- **SOAP:** no aplica (ADR-009/013).

---

## Cómo trabajar en el repo

```bash
git switch -c feat/mi-cambio
./mvnw verify && node --test src/test/js/*.test.mjs   # en verde antes de pushear
git push -u origin feat/mi-cambio                      # y Pull Request hacia main
```

Nadie commitea directo a `main`. Commits con [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`, `test:`, `refactor:`).

---

## Documentación y entregas

- **Entrega final (04/12):** [índice](entrega-final/LEEME.md) · [informe de testing (Clase 15)](entrega-final/Clase15_Grupo5_Ecommerce_Testing.md) · [documento final](entrega-final/DOCUMENTO_FINAL.md) · [manual](entrega-final/MANUAL_DE_USUARIO.md) · [declaración de IA](entrega-final/DECLARACION_USO_IA.md) · [ADR-015](docs/adr/adr-015.md) · [ADR-016](docs/adr/adr-016.md) · [PDF](entrega-final/pdf/)
- **3.er checkpoint (20/11):** [resumen](entrega-3/RESUMEN.md) · [plan de pruebas](entrega-3/PLAN_DE_PRUEBAS.md) · [matriz de trazabilidad](entrega-3/MATRIZ_TRAZABILIDAD.md) · [manual de usuario](entrega-3/MANUAL_DE_USUARIO.md) · [declaración de uso de IA](entrega-3/DECLARACION_USO_IA.md) · [PDF](entrega-3/pdf/) · [presentación](entrega-3/presentacion/Presentacion_Checkpoint3_GOMARKET.pdf)
- **IA:** [ficha de gobernanza](docs/ia/FICHA_IA.md) · [ADR-012](docs/adr/adr-012.md)
- **Diseño (06/11):** entregado por Teams (documento de diseño, BRD, historias de usuario, contratos y diagramas)
- **Entregas anteriores:** [Checkpoint 1](ENTREGA_CHECKPOINT_1.md) · [clase 10 (REST)](entrega-clase10/LEEME.md) · [arquitectura del front](docs/ARQUITECTURA_FRONT.md) · [prototipo Figma](figma-checkpoint-1/README.md)

### Uso de IA generativa

Este proyecto usó asistentes de IA (Claude Code y Codex) para implementar, documentar y revisar, con revisión y pruebas del equipo. El detalle está en la [declaración de uso de IA](entrega-final/DECLARACION_USO_IA.md).
