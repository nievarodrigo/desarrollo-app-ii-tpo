# GOMARKET · Manual de usuario (v3, entrega final — 04/12/2026)

Grupo 5 · Desarrollo de Aplicaciones II. Público: clientes y administradores de la tienda. Estructura según ISO/IEC/IEEE 26514 y el marco Diátaxis: **tutorial** (aprender), **guías** (resolver una tarea), **referencia** (consultar) y **explicación** (entender).

GOMARKET es una tienda online de tecnología, audio, hogar, oficina y deportes. Este manual explica cómo usarla como **cliente** y como **administrador**, y al final cómo ponerla en marcha.

> Es una tienda de demostración: los pedidos no generan cobros reales.

---

## 1. Primeros pasos

Abrí **http://localhost:8080/ecommerce/** (con el servidor levantado) o la versión publicada en <https://landing-ecommerce-tau.vercel.app>. En la versión publicada no hay servidor: el catálogo funciona y las compras se simulan en el navegador, con un aviso que lo indica.

**Cuentas de prueba**

| Rol | Email | Contraseña |
|---|---|---|
| Cliente | `cliente@gomarket.com.ar` | `cliente123` |
| Administrador | `admin@gomarket.com.ar` | `admin123` |

**Temas.** Arriba a la derecha podés elegir entre 3 temas visuales. La tienda recuerda tu elección.

---

## Tutorial · Tu primera compra en 5 minutos

Las capturas son de la tienda real corriendo en WildFly (20/11/2026).

**1. Abrí la tienda.** Vas a ver el catálogo con los productos destacados.

![Catálogo](../entrega-3/capturas/01-catalogo.png)

**2. Buscá como hablás.** Escribí *auriculares baratos hasta 300 mil* en el buscador y apretá Enter. La tienda arma los filtros sola: categoría Audio, más baratos primero y precio máximo $300.000. Cada filtro es una ficha que podés quitar.

![Búsqueda en lenguaje natural](../entrega-3/capturas/02-busqueda-lenguaje-natural.png)

**3. Ingresá.** Menú *Cuenta* › *Ingresar*, con `cliente@gomarket.com.ar` / `cliente123`.

![Ingreso](../entrega-3/capturas/03-ingreso.png)

**4. Agregá un producto y abrí el carrito.** Revisá cantidades, envío y total.

![Carrito](../entrega-3/capturas/04-carrito.png)

**5. Confirmá la compra.** Vas a ver *Pedido recibido* con su código.

![Pedido recibido](../entrega-3/capturas/05-pedido-recibido.png)

**6. Consultá el estado.** Tocá *Consultar estado*: el pedido ya está *procesado*.

![Pedido procesado](../entrega-3/capturas/06-pedido-procesado.png)

---

# Guías prácticas

## 2. Buscar productos

### 2.1 Búsqueda común

Escribí en el buscador de la cabecera. Los resultados se actualizan mientras escribís.

- No importan los acentos ni las mayúsculas: `cafe` encuentra *Cafetera*.
- Si escribís varias palabras, se muestran los productos que tienen **todas**.
- **Esc** borra la búsqueda.

### 2.2 Búsqueda con IA (lenguaje natural)

Escribí lo que buscás como se lo dirías a un vendedor y tocá la **varita ✦** del buscador (o apretá **Enter**):

> *auriculares baratos hasta 300 mil*
> *los mejor valorados de deportes en stock*
> *silla de oficina hasta $120.000*

La tienda interpreta la frase y aplica los filtros (categoría, orden, precio máximo, sólo con stock). Arriba del listado vas a ver cada filtro como una **ficha**: tocá la ✕ de una ficha para quitarlo.

- El aviso "Interpretamos tu búsqueda con IA" indica que respondió el modelo de IA. Si dice "(modo básico)", la IA no estaba disponible o tardó más de 5 segundos y se usaron reglas simples: los resultados igual son útiles.
- No escribas datos personales (emails, números de tarjeta) ni precios en otra moneda: la tienda te va a pedir que reformules.
- La **varita** manda cualquier frase a la IA, aunque sea una palabra (*monitor* → Tecnología). Con **Enter**, la IA se activa con frases de 3 palabras o más; con menos, es la búsqueda común por texto. En los dos casos hace falta que la tienda esté conectada al servidor.

### 2.3 Filtros y orden

En el panel de filtros podés:

- Elegir una **categoría** (también desde las tarjetas de categorías de la portada).
- Marcar **Sólo con stock**.
- Mover el control de **precio máximo**.
- **Ordenar** por relevancia, precio (menor o mayor), mejor puntuados o nombre.

Al lado de cada categoría se ve cuántos productos hay. **Limpiar filtros** vuelve todo al estado inicial.

### 2.4 Detalle de un producto

Tocá un producto para ver su descripción, precio, cuotas, stock disponible y puntaje.

---

## 3. Carrito y compra

1. Tocá **Agregar al carrito** en un producto.
2. Abrí el carrito con el ícono de la cabecera. Ahí podés:
   - subir o bajar cantidades con **+** y **−** (no deja superar el stock),
   - **quitar** un producto o **vaciar** el carrito.
3. El total incluye el envío: es **gratis desde $150.000**; si no, cuesta $8.900.
4. Tocá **Confirmar compra**. Si no ingresaste, la tienda te pide que ingreses primero.
   - Podés comprar con la cuenta de cliente de prueba o con una cuenta que crees vos (*Crear cuenta*): con el servidor, la cuenta se guarda en él y queda lista para comprar.
5. Vas a ver el **código de pedido** y su estado:
   - **PENDIENTE**: el pedido fue aceptado y espera ser procesado.
   - **PROCESADO**: ya se procesó. Usá **Consultar estado** para actualizar.
   - **ERROR_ENVIO**: hubo un problema momentáneo; la tienda lo reintenta sola, no hace falta comprar de nuevo.

**¿Y si otra persona compra lo mismo al mismo tiempo?** El stock se descuenta en el momento de confirmar. Si alguien se llevó las últimas unidades, la tienda te avisa que no hay stock suficiente y tu pedido no se crea. Si cancelás un pedido, sus unidades vuelven a estar disponibles.

**¿Se me cortó la conexión al confirmar?** Volvé a tocar **Confirmar compra** con el mismo carrito. La tienda reconoce que es la misma compra y **no la duplica**.

El carrito se guarda en tu navegador: si cerrás la pestaña, sigue ahí.

---

## 4. Tu cuenta

- **Registrarte:** menú de cuenta → *Crear cuenta*: nombre, correo y una contraseña de 8 caracteres o más. Toda cuenta nueva es de cliente y queda guardada en el servidor (sigue existiendo aunque el servidor se reinicie).
- **Ingresar / salir:** menú de cuenta.
- Después de **5 intentos fallidos** la cuenta se bloquea unos minutos por seguridad.
- La sesión dura **15 minutos**. Si vence mientras comprás, la tienda te pide ingresar de nuevo y **el carrito no se pierde**.
- **Mis pedidos:** menú de cuenta → *Mis pedidos*. Muestra tus últimos pedidos (hasta 50), del más nuevo al más viejo, con su estado y total. Si todavía no compraste, lo dice.
- Cada cliente ve **sólo sus propios pedidos**: el pedido de otra persona no aparece ni se puede consultar.

![«Mis pedidos» con los pedidos de la cuenta de cliente y su estado](capturas/07-mis-pedidos.png)

---

## 5. Administrador

Con la cuenta de administrador, además:

- **Padrón de usuarios:** menú de cuenta → *Panel de administración* (lista de cuentas registradas).
- **Confirmar pedidos** (desde la API): un pedido sólo se confirma cuando está PROCESADO. Si se manda `If-Match` y el pedido cambió mientras tanto, la API responde 412 y hay que volver a consultarlo.
- **Cancelar pedidos** de cualquier cliente (salvo los ya confirmados).
- **Mensajes con problemas (DLQ):** `GET /api/v1/admin/mensajeria/dlq` lista los mensajes que no se pudieron procesar después de 3 intentos. Una vez corregida la causa, `POST /api/v1/admin/mensajeria/dlq/{idMensaje}/reprocesar` vuelve a enviar el pedido (sólo si todavía espera procesamiento; si ya avanzó, responde 409 y el mensaje queda como registro).
- **Estado y apagado de la IA:** `GET /api/v1/admin/ia` muestra si está habilitada, el modelo, la versión del prompt, el estado del circuito y las métricas (consultas, fallback, latencia, tokens, costo). `PUT /api/v1/admin/ia/habilitada` con `{"habilitada": false}` la apaga sin reiniciar: la búsqueda sigue en modo básico.
- **Avisos de pedidos confirmados:** `GET /api/v1/admin/eventos` muestra qué recibieron notificaciones, auditoría y estadísticas.
- **Forzar reenvío:** `POST /api/v1/admin/mensajeria/reenviar` vuelve a enviar ya mismo los pedidos que quedaron en ERROR_ENVIO (normalmente se hace solo cada 5 segundos).

> Confirmar pedidos, cancelar y la DLQ se usan desde la API: la colección `api/GOMARKET.postman_collection.json` trae todos los pasos en orden (se abre en Postman o se corre con Newman).

---

# Referencia

## 6. Mensajes que podés ver

| Mensaje | Qué significa | Qué hacer |
|---|---|---|
| "No hay más stock disponible de ese producto" | Llegaste al stock máximo | Nada: no se puede agregar más |
| "Pedido aceptado para procesar" | El pedido entró | Consultá el estado en unos segundos |
| "Pedido simulado localmente" | Estás en la versión publicada, sin servidor | Es una demo |
| "¿Podés reformular?" | La búsqueda con IA tenía datos personales u otra moneda | Escribila en pesos y sin datos personales |
| "Demasiados intentos" | Cuenta bloqueada temporalmente | Esperá los minutos indicados |
| "Hiciste muchas búsquedas con IA seguidas" | Más de 30 búsquedas con IA en un minuto | Esperá los segundos indicados o usá la búsqueda común |
| "El pedido cambió desde la última vez que lo consultaste" | Otra persona lo modificó antes | Volvé a consultarlo y repetí la acción |

---

## Estados de un pedido

| Estado | Qué significa |
|---|---|
| PENDIENTE | La tienda aceptó el pedido y lo está procesando |
| ERROR_ENVIO | Hubo un problema momentáneo; se reintenta solo, no hay que comprar de nuevo |
| PROCESADO | El pedido fue procesado y espera la confirmación |
| CONFIRMADO | Un administrador lo confirmó (se avisa a notificaciones, auditoría y estadísticas) |
| CANCELADO | Lo canceló el cliente o un administrador |

# Explicación

## ¿Cómo funciona la búsqueda con IA?

Tu frase pasa por un intermediario de la tienda (el *gateway de IA*) antes de llegar al modelo. Si contiene datos personales o un intento de manipulación, no se envía. Si el modelo tarda más de 5 segundos o no está disponible, la tienda usa reglas simples y te avisa con "modo básico". La IA sólo **sugiere** filtros: nunca compra ni cambia nada por vos.

## 7. Anexo: puesta en marcha (para el equipo y los docentes)

**Requisitos:** sólo `bash`, `curl` y `tar` (Linux o macOS). Si no hay Java 17 ni WildFly 41, el script los descarga a `.herramientas/` dentro del proyecto. Alternativa en cualquier sistema operativo: Docker.

```bash
git clone https://github.com/nievarodrigo/desarrollo-app-ii-tpo.git && cd desarrollo-app-ii-tpo
./scripts/levantar.sh                 # un comando: app + base H2 + broker Artemis → http://localhost:8080/ecommerce/
# o bien
docker compose up --build             # misma app en un contenedor

# Pruebas (en otra terminal, con el sistema levantado)
./mvnw verify                                             # 305 tests + umbral de cobertura
node --test src/test/js/*.test.mjs                        # 110 tests del front
cd e2e && npm ci && npx playwright install chromium && npx playwright test && cd ..   # E2E + accesibilidad
e2e/node_modules/.bin/newman run api/GOMARKET.postman_collection.json              # API
./scripts/pruebas/resiliencia.sh                          # kill -9 del broker + DLQ
k6 run carga/carga.js                                     # carga: 50 usuarios × 5 min
```

**Variables de entorno**

| Variable | Para qué | Si falta |
|---|---|---|
| `GOMARKET_JWT_SECRET` | Firmar los tokens (32+ caracteres) | El script genera una al azar en `.secretos/jwt` (ignorado por git) y la reutiliza |
| `GOMARKET_IA_PROVEEDOR` | `local`: la búsqueda usa el modelo local de Ollama | `anthropic` (Claude) |
| `ANTHROPIC_API_KEY` | Búsqueda con Claude | La búsqueda usa el modo básico (reglas) |
| `GOMARKET_IA_MODELO` | Cambiar el modelo de IA | `claude-haiku-5-5` |
