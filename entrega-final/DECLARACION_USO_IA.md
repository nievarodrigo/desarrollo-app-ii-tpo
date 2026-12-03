# Declaración de uso de IA generativa · GOMARKET · Grupo 5

Desarrollo de Aplicaciones II · Comisión Viernes TM · **Entrega final (04/12/2026)** — actualiza la versión del 3.er checkpoint
Integrantes: Rodrigo Nieva, Folco Suarez, Iván Karkoszka, Tomás Ruzak, Nicolás Massimino.

Esta declaración cumple la condición G8 de los criterios de testing (sección 8) y la regla de la Clase 14: *usar IA sin declararlo en el TPO* está prohibido. Distingue los dos usos que plantea la cátedra: la **IA como herramienta del equipo** (no queda dentro del sistema) y la **IA como componente del producto** (la búsqueda en lenguaje natural).

## 1. IA como herramienta del equipo

| Herramienta | Modelo | Para qué se usó en el 3.er checkpoint | Qué hizo el equipo |
|---|---|---|---|
| Claude Code (Anthropic) | Claude Opus 5.5 | Implementación de la resiliencia REST (Idempotency-Key, ETag, Problem Details), de la mensajería (DLQ, consumidor idempotente, reenvío, tópico), del gateway de IA, del pipeline de CI, de los tests y de los scripts de demo; redacción del plan de pruebas, la matriz, el manual, los ADR 011–012 y el material de preparación de la exposición; armado de la presentación | Definió el alcance y las prioridades, decidió que SOAP no aplica, revisó los cambios, ejecutó las pruebas contra WildFly, ajusta el código en commits propios y defiende cada parte |
| Claude Code (agente verificador) | Claude Opus 5.5 | Revisión independiente del checkpoint: encontró 7 problemas (fuga de un cupo del bulkhead, replay con estado viejo, CI que no fallaba con tests de JS, evidencia ignorada por `.gitignore`, afirmaciones exageradas en los documentos) | Se corrigieron todos y se sumaron tests de regresión |
| Codex (OpenAI) | (el que asigna la CLI) | Propuesta de logo en HTML/CSS con la paleta de la marca (una G con un punto; finalmente no se usó) | Revisión visual y decisión de no usarlo |
| Codex (OpenAI) | (el que asigna la CLI) | Datos de 115 productos de ejemplo del catálogo (nombres, descripciones, precios, stock), con reglas fijadas por el equipo: marcas inventadas, rangos de precio, categorías y dibujos permitidos | Validación automática (ids, SKU, campos, marcas reales, rangos) y revisión de muestras antes de incorporarlos |
| Claude Code (Anthropic) | Claude Opus 5.5 | Adapter del modelo local (`ModeloLocal`, Ollama), prompt `busqueda-v3`, botón de búsqueda con IA, logo actual (bolsa en CSS) y 12 ilustraciones nuevas de productos | Pruebas en la tienda, eval set contra el modelo local (92 %) y revisión visual |
| Claude Code (Anthropic) con Claude in Chrome | Claude Opus 5.5 | Pruebas exploratorias de punta a punta en el navegador (41 pruebas, `INFORME-PRUEBAS.pdf`), 5 arreglos chicos que salieron de ahí y actualización de las capturas del manual | Pidió la prueba, revisó el informe y los arreglos antes de commitearlos |

### 1.1 Entrega final (01–04/12)

| Herramienta | Modelo | Para qué se usó | Qué hizo el equipo | Cómo se verificó |
|---|---|---|---|---|
| Claude Code (Anthropic) | Claude Opus 5.5 | Arranque con un comando (`levantar.sh`), Dockerfile y compose; pipeline de CI con SonarQube, ZAP, gitleaks, Trivy, Newman, Schemathesis, Playwright/axe, k6 y resiliencia; colección Newman; E2E; tests de JWT inválidos, de salida del modelo, de matriz de transiciones, de valores límite y de adaptadores JMS; Mis pedidos; registro contra el servidor; usuarios con JPA (V5); reproceso de la DLQ; cabeceras de seguridad; redacción del informe de testing, del documento final y de los ADR 015–016 | Definió prioridades y alcance (SOAP no aplica, no exigir Docker), decidió no reescribir el historial y documentar los falsos positivos, revisó cada cambio y lo defiende | Cada cambio corrió en la CI (7 jobs) y contra WildFly local. Se ensayó la verificación en vivo con 8 mutaciones manuales |
| Claude Code (Anthropic) | Claude Opus 5.5 | Diagnóstico de los hallazgos de SonarQube (33 bugs, 3 vulnerabilidades) y de ZAP | Aceptó las correcciones salvo una. La primera propuesta para S3551 (agregar `synchronized` a un EJB) generó 2 bugs críticos nuevos (S2654) y se reemplazó por un cerrojo privado en la clase base | Nuevo análisis: Quality Gate OK |
| Claude Code (agente auditor independiente) | Claude Opus 5.5 | Auditoría de solo lectura contra la rúbrica del docente y los criterios de la Clase 15 (02/12) | Encontró inconsistencias de números en los documentos, el bloqueo de cuenta por terceros (DEF-19), el body sin tope (DEF-20) y el riesgo del stock (DEF-16); todo se corrigió | Nuevas pruebas (`BloqueoPorIpTest`, `TamanioMaximoFilterTest`, `InventarioJpaTest`) y la CI |
| Claude in Chrome (Anthropic) | Claude Opus 5.5 | Carga y actualización del tablero Trello: una tarjeta por caso de prueba y por defecto, generadas desde `entrega-final/casos.py`, con el responsable asignado según los roles | Definió los roles del equipo (Líder, Back, Front, Datos, QA) y revisó el tablero; cada tarjeta quedó asignada al dueño de su área | Conteo de tarjetas por lista contra el informe |
| axe-core 4.14 (motor de reglas, no generativo) | — | Detección de barreras WCAG 2.2 AA | Corrigió los 4 tipos de violación | Re-ejecución sin violaciones serias |

**Errores de la IA que detectamos** (también en el informe de testing, 8.2):
- `synchronized` en un EJB (S2654), detectado por el Quality Gate.
- JWT de ejemplo escritos literales en la colección, que gitleaks marcó como secretos. Ahora se generan al ejecutar.
- El primer Quality Gate contaba code smells críticos (`critical_violations`), que no es lo que pide la cátedra. Se cambió por el rating A de confiabilidad.

**Reglas que seguimos** (Clase 14, diapositiva 9):
- Tareas chicas y con contexto; cada parte se probó con tests o contra WildFly antes de darla por buena.
- Ningún secreto ni dato real en los prompts: las claves se generan localmente (`.secretos/`, ignorado por git) y los datos son de prueba.
- No se aceptaron dependencias desconocidas: la única nueva es el SDK oficial de Anthropic para Java (`com.anthropic:anthropic-java`).
- Nada se declara como "probado" sin ejecución: lo que no se pudo verificar (el modelo de producción, Claude Haiku, sin API key) figura como pendiente en el RESUMEN y en el plan de pruebas.

**Responsabilidad:** el código entregado es del equipo. Cada integrante debe poder explicar la parte que expone y responder sobre código que no escribió (eliminatoria E8).

### 1.2 Entregas anteriores (checkpoint 1, diseño y 2.ª entrega)

| Entrega | Herramienta | Para qué se usó | Qué hizo el equipo | Dónde se ve |
|---|---|---|---|---|
| Checkpoint 1 y front (04–17/09) | Claude Code (Anthropic) · Claude Opus 5 | Diseño e implementación de la landing de la tienda a partir del prompt `PROMPT_CLAUDE_LANDING.md`, cambio de marca y README como producto (commit `b486bf4`, con el trailer de Claude Opus 5) | Rodrigo escribió el prompt (la tienda tenía que parecer real, no una página sobre la materia), revisó el resultado y lo adaptó | `PROMPT_CLAUDE_LANDING.md` y el historial de git |
| Diseño (06/11) | Codex (OpenAI) | Asistencia de revisión, implementación parcial del generador del informe y de los diagramas, y redacción de partes del documento de diseño | Definió la arquitectura, los componentes y las decisiones; revisó y expuso el diseño | README de la entrega de diseño, que ya lo declaraba (material entregado el 06/11; esa carpeta no está versionada en este repositorio) |
| 2.ª entrega (13/11) | Claude Code (Anthropic) · Claude Sonnet 5.5 (trailer de los 5 commits del 12/11) | Implementación del patrón State con 409, autenticación JWT con roles, verificación de la mensajería JMS (MDB), primeros tests unitarios, el resumen de la entrega y el guion de defensa. También **redactó la lista de tarjetas sugeridas para el tablero** (`JIRA.md`) a partir de un prompt que pedía escribirlas «en lenguaje simple, como de estudiantes universitarios» | Rodrigo escribió el prompt con la consigna y las restricciones (sin SOAP, no tocar main, commits chicos); el equipo cargó las tarjetas en el tablero y revisó el código | Carpeta `.entrega2/` (`PROMPT.md`, `RESUMEN.md`, `JIRA.md`), en el historial del repositorio |

**Corrección de una afirmación anterior.** `.entrega2/JIRA.md` decía «Las armamos nosotros a mano (no se cargaron solas)». Es inexacto. La carga en el tablero la hizo el equipo, pero el texto de las tarjetas lo redactó la IA. El prompt menciona «grupo 6» por un error de numeración que venía de la versión del diseño del 06/11 (`entrega-diseno/_version-06-11`). Somos el Grupo 5. Esa carpeta era material de trabajo de la 2.ª entrega. En la entrega final se quitó del árbol del repositorio (`.gitignore`), pero **sigue en el historial y se declara acá**.

**Alcance.** Esta declaración registra todo el uso de IA que dejó rastro en el repositorio: prompts, documentos generados y los commits con el trailer `Co-Authored-By`. Al 02/12 había 69 commits con ese trailer: 63 de Claude Opus 5.5 (3.er checkpoint y entrega final; los arreglos del 03/12 suman más), 5 de Claude Sonnet 5.5 (2.ª entrega) y 1 de Claude Opus 5 (checkpoint 1). El uso individual que no dejó rastro (por ejemplo, consultas para estudiar un tema) lo declara cada integrante en la defensa.

## 2. IA como componente del producto

| Aspecto | Detalle |
|---|---|
| Feature | Búsqueda en lenguaje natural: la frase del cliente se convierte en filtros sugeridos del catálogo |
| Proveedor y modelo | Anthropic, `claude-haiku-5-5` (configurable con `GOMARKET_IA_MODELO`); justificación y costos en ADR-012 |
| Arquitectura | Detrás de `GatewayIA` (Facade + Adapter); la capa de negocio nunca llama al SDK |
| Datos que se envían | Sólo la frase de búsqueda, delimitada como dato. El gateway bloquea emails y números de tarjeta antes de enviar. No se envían datos de cuentas ni pedidos |
| Controles | Timeout de 5 s, circuit breaker, bulkhead, límite de uso por IP, salida validada contra el esquema y fallback por reglas |
| Humano en el circuito | El modelo sólo sugiere filtros; el usuario los ve como fichas y puede quitarlos. No compra, no cambia precios ni stock |
| Apagado | `GOMARKET_IA_HABILITADA=false` o el endpoint de administración: el sistema sigue con el fallback |
| Evidencia | Eval set versionado con umbrales que corre en el CI (ver `docs/ia/FICHA_IA.md`); casos de inyección, PII, fuera de dominio y proveedor caído en Newman y en los tests del gateway (informe de testing, 8.4) |
