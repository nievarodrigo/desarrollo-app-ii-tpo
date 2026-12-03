| Id | Defecto | Severidad | Estado |
|---|---|---|---|
| DEF-01 | «Mis pedidos» no estaba implementado | Mayor | Cerrado |
| DEF-02 | Las cuentas registradas en la tienda no podían comprar | Crítica | Cerrado |
| DEF-03 | PUT /admin/ia/habilitada con cuerpo {} apagaba la IA | Mayor | Cerrado |
| DEF-04 | La política de IA no detectaba tarjetas escritas con espacios o guiones | Crítica | Cerrado |
| DEF-05 | El front podía quedar esperando para siempre si la API no respondía (SEC-07) | Mayor | Cerrado |
| DEF-06 | Contraste insuficiente en etiquetas de sección y stock bajo | Menor | Cerrado |
| DEF-07 | Nombre accesible del botón «Agregar» no incluía el texto visible | Menor | Cerrado |
| DEF-08 | aria-label en <p> sin rol y rango de precio sin label | Menor | Cerrado |
| DEF-09 | Un pedido ajeno respondía 403 (confirmaba que el id existía) | Menor | Cerrado |
| DEF-10 | JWT de 30 minutos (la política pide 15) | Menor | Cerrado |
| DEF-11 | Búsqueda sin límite de longitud | Menor | Cerrado |
| DEF-12 | Página de bienvenida de WildFly sin CSP ni nosniff y fuentes de terceros sin SRI | Menor | Cerrado |
| DEF-13 | 33 bugs y 3 vulnerabilidades en el análisis estático | Mayor | Cerrado |
| DEF-14 | El reproceso de la DLQ no existía | Mayor | Cerrado |
| DEF-15 | Las cuentas creadas por registro se pierden al reiniciar el servidor | Crítica | Cerrado |
| DEF-16 | El stock no se descuenta al confirmar un pedido | Crítica | Cerrado |
| DEF-17 | ZAP marca SQL Injection (booleana) intermitente en POST /ia/interpretar | Menor | Cerrado |
| DEF-18 | Jackson 2.15.2 (transitivo de Flyway y del SDK de Anthropic) con 7 CVE altas | Mayor | Cerrado |
| DEF-19 | Cualquiera podía bloquear 15 minutos la cuenta de otro (por ejemplo, la del admin) con 5 intentos fallidos | Crítica | Cerrado |
| DEF-21 | Tras un reinicio se perdía el registro de la DLQ y el pedido quedaba sin forma de reprocesarse | Crítica | Cerrado |
| DEF-20 | La API aceptaba cuerpos de cualquier tamaño | Mayor | Cerrado |

**21 defectos registrados · 21 cerrados · 0 abiertos** (Bloqueantes: 0 · Críticos: 0 · Mayores: 0 de 3 admitidos, con workaround · Menores: 0).

**DEF-01 · «Mis pedidos» no estaba implementado**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Alta |
| HU | HU09 |
| Pasos para reproducir | Ingresar como cliente → menú de cuenta → Mis pedidos |
| Esperado | Listado de los pedidos propios |
| Obtenido | Aviso «El historial de pedidos llega con el componente Pedido» |
| Evidencia | INFORME-PRUEBAS.pdf (prueba 38) |
| Estado | Cerrado |
| Causa raíz | La HU quedó fuera del 3.er checkpoint por tiempo; el front tenía el botón sin backend. |
| Detectado por | Prueba exploratoria (20/11) |
| Responsable (dueño del área) | Rodrigo |

**DEF-02 · Las cuentas registradas en la tienda no podían comprar**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Alta |
| HU | HU08 |
| Pasos para reproducir | Registrarse en la tienda con WildFly → agregar al carrito → confirmar |
| Esperado | Compra aceptada |
| Obtenido | La cuenta sólo existía en el navegador: el servidor respondía 401 |
| Evidencia | INFORME-PRUEBAS.pdf · E2E-02 |
| Estado | Cerrado |
| Causa raíz | El registro del front escribía en localStorage y nunca llamaba a POST /auth/registro. |
| Detectado por | Prueba exploratoria (20/11) |
| Responsable (dueño del área) | Tomás |

**DEF-03 · PUT /admin/ia/habilitada con cuerpo {} apagaba la IA**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Media |
| HU | HU07 |
| Pasos para reproducir | PUT /admin/ia/habilitada con {} y token ADMIN |
| Esperado | 400 (falta el campo) |
| Obtenido | 200 y la IA quedaba deshabilitada |
| Evidencia | Newman 03 («sin campo → 400») |
| Estado | Cerrado |
| Causa raíz | El record usaba boolean primitivo: un campo ausente se deserializaba como false. |
| Detectado por | Exploración previa a la colección Newman (01/12) |
| Responsable (dueño del área) | Iván |

**DEF-04 · La política de IA no detectaba tarjetas escritas con espacios o guiones**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Alta |
| HU | HU04 |
| Pasos para reproducir | POST /ia/interpretar «mi tarjeta es 4111 1111 1111 1111» |
| Esperado | aclarar sin llamar al proveedor |
| Obtenido | sugerencia: el texto llegaba al modelo |
| Evidencia | Newman 04 · GatewayIATest |
| Estado | Cerrado |
| Causa raíz | La regex sólo aceptaba 13–19 dígitos seguidos. |
| Detectado por | Colección Newman (01/12) |
| Responsable (dueño del área) | Rodrigo |

**DEF-05 · El front podía quedar esperando para siempre si la API no respondía (SEC-07)**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Media |
| HU | HU02 |
| Pasos para reproducir | Simular una API colgada y buscar o comprar |
| Esperado | Corte con mensaje a los pocos segundos |
| Obtenido | La promesa de fetch quedaba pendiente indefinidamente |
| Evidencia | cliente-http.test.mjs · Clase 11 (SEC-07 NO CUMPLE) |
| Estado | Cerrado |
| Causa raíz | fetch no tiene timeout por defecto y no se usaba AbortSignal. |
| Detectado por | Revisión de la matriz SEC (02/12) |
| Responsable (dueño del área) | Tomás |

**DEF-06 · Contraste insuficiente en etiquetas de sección y stock bajo**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Media |
| HU | RNF-04 |
| Pasos para reproducir | axe sobre la tienda a 360/768/1280 px |
| Esperado | Contraste ≥ 4.5:1 (WCAG 1.4.3) |
| Obtenido | 4.23:1 en la etiqueta de sección y 2.77:1 en «stock bajo» |
| Evidencia | e2e/tests/accesibilidad.spec.mjs |
| Estado | Cerrado |
| Causa raíz | Se usaba el color de acento y mostaza puros sobre fondos claros. |
| Detectado por | axe en Playwright (01/12) |
| Responsable (dueño del área) | Tomás |

**DEF-07 · Nombre accesible del botón «Agregar» no incluía el texto visible**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Baja |
| HU | HU02 |
| Pasos para reproducir | axe sobre la grilla de productos |
| Esperado | El nombre accesible empieza con el texto visible (WCAG 2.5.3) |
| Obtenido | aria-label «Agregar X al carrito» con texto visible distinto |
| Evidencia | e2e/tests/accesibilidad.spec.mjs |
| Estado | Cerrado |
| Causa raíz | aria-label armado sin partir del texto del botón. |
| Detectado por | axe en Playwright (01/12) |
| Responsable (dueño del área) | Tomás |

**DEF-08 · aria-label en <p> sin rol y rango de precio sin label**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Baja |
| HU | HU01 |
| Pasos para reproducir | axe sobre la tienda |
| Esperado | Atributos ARIA válidos y todo control con label |
| Obtenido | aria-prohibited-attr y label (crítica) |
| Evidencia | e2e/tests/accesibilidad.spec.mjs |
| Estado | Cerrado |
| Causa raíz | Marcado de testimonios y filtro de precio sin revisar con un validador. |
| Detectado por | axe en Playwright (01/12) |
| Responsable (dueño del área) | Tomás |

**DEF-09 · Un pedido ajeno respondía 403 (confirmaba que el id existía)**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Media |
| HU | HU03 |
| Pasos para reproducir | Cliente B: GET /pedidos/{id de A} |
| Esperado | 404, igual que un id inexistente |
| Obtenido | 403 «Ese pedido pertenece a otro cliente» |
| Evidencia | FlujoPedidoTest · Newman 02 |
| Estado | Cerrado |
| Causa raíz | Se distinguía «no existe» de «no es tuyo». |
| Detectado por | Revisión del eje D (01/12) |
| Responsable (dueño del área) | Iván |

**DEF-10 · JWT de 30 minutos (la política pide 15)**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Baja |
| HU | HU08 |
| Pasos para reproducir | Ingresar y leer expiraEnSegundos |
| Esperado | 900 |
| Obtenido | 1800 |
| Evidencia | JwtInvalidosTest · Newman 01 |
| Estado | Cerrado |
| Causa raíz | Valor fijado en el 2.º parcial y no revisado. |
| Detectado por | Revisión del eje D (01/12) |
| Responsable (dueño del área) | Iván |

**DEF-11 · Búsqueda sin límite de longitud**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Baja |
| HU | HU01 |
| Pasos para reproducir | GET /productos?q=<10 000 caracteres> |
| Esperado | 400 |
| Obtenido | 200 (se procesaba el texto entero) |
| Evidencia | Newman 00 |
| Estado | Cerrado |
| Causa raíz | Faltaba validación de entrada en el controller. |
| Detectado por | Revisión del eje D (01/12) |
| Responsable (dueño del área) | Tomás |

**DEF-12 · Página de bienvenida de WildFly sin CSP ni nosniff y fuentes de terceros sin SRI**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Media |
| HU | RNF-03 |
| Pasos para reproducir | ZAP baseline sobre localhost:8080 |
| Esperado | 0 Medium sin justificar |
| Obtenido | 2 Medium: CSP ausente en / y SRI ausente en Google Fonts |
| Evidencia | reportes-zap/baseline.json |
| Estado | Cerrado |
| Causa raíz | La raíz de Undertow no pasa por el filtro de la app; las fuentes venían de Google. |
| Detectado por | ZAP en la CI (02/12) |
| Responsable (dueño del área) | Rodrigo |

**DEF-13 · 33 bugs y 3 vulnerabilidades en el análisis estático**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Alta |
| HU | RNF-02 |
| Pasos para reproducir | Análisis de SonarQube con el Quality Gate de la cátedra |
| Esperado | Gate aprobado (rating A) |
| Obtenido | Rating D en confiabilidad, C en seguridad |
| Evidencia | job sonarqube (gate-sonarqube.sh) |
| Estado | Cerrado |
| Causa raíz | Promesas sin manejar, Math.random en sal y código de pedido, SecureRandom por llamada, synchronized perdido. |
| Detectado por | SonarQube en la CI (02/12) |
| Responsable (dueño del área) | Rodrigo |

**DEF-14 · El reproceso de la DLQ no existía**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Media |
| HU | HU07 |
| Pasos para reproducir | ADMIN quiere reprocesar un mensaje muerto |
| Esperado | Endpoint de reproceso |
| Obtenido | Sólo se podía ver la DLQ |
| Evidencia | ReprocesoDlqTest |
| Estado | Cerrado |
| Causa raíz | Se había implementado sólo la lectura. |
| Detectado por | Revisión del eje C (01/12) |
| Responsable (dueño del área) | Iván |

**DEF-15 · Las cuentas creadas por registro se pierden al reiniciar el servidor**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Media |
| HU | HU08 |
| Pasos para reproducir | Registrar una cuenta → reiniciar WildFly → ingresar |
| Esperado | La cuenta sigue existiendo |
| Obtenido | 401: el repositorio de usuarios es en memoria (los pedidos sí persisten) |
| Evidencia | UsuarioJpaTest · resiliencia.sh (R1) |
| Estado | Cerrado |
| Causa raíz | Los usuarios no se habían migrado a JPA (sólo pedidos, outbox e inbox). Se agregó UsuarioJpa + V5 + semilla al arrancar. |
| Detectado por | Prueba de resiliencia (02/12) |
| Responsable (dueño del área) | Folco |

**DEF-16 · El stock no se descuenta al confirmar un pedido**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Media |
| HU | HU02 |
| Pasos para reproducir | Comprar las 8 unidades de un producto y volver a comprar |
| Esperado | El segundo pedido se rechaza por falta de stock |
| Obtenido | Se aceptaba: el catálogo era de sólo lectura (JSON semilla) |
| Evidencia | InventarioJpaTest · ReservaDeStockTest · prueba en vivo (2 compras simultáneas de la última unidad: 202 y 400) |
| Estado | Cerrado |
| Causa raíz | El diseño validaba stock pero no definía la reserva (la reserva vía ERP se descartó con SOAP). Se agregó V6 stock_producto con UPDATE condicional atómico en la transacción del pedido y devolución al cancelar. |
| Detectado por | Revisión de reglas de negocio (02/12) y auditoría |
| Responsable (dueño del área) | Folco |

**DEF-17 · ZAP marca SQL Injection (booleana) intermitente en POST /ia/interpretar**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Menor / Media |
| HU | HU04 |
| Pasos para reproducir | Escaneo activo de ZAP (regla 40018) sobre /ia/interpretar con payloads AND/OR '1'='1' |
| Esperado | 0 alertas High |
| Obtenido | 1 High en 2 de 8 corridas |
| Evidencia | reportes-zap/api.json (run 46933432475) |
| Estado | Cerrado |
| Causa raíz | Falso positivo: el endpoint no usa SQL y las respuestas a los tres payloads son idénticas; la variación la producía el propio escaneo, que con token ADMIN prendía y apagaba la IA vía PUT /admin/ia/habilitada. Se excluyó ese endpoint del escaneo activo (lo prueban Newman y Schemathesis); todas las reglas siguen activas en el resto de la API. |
| Detectado por | ZAP en la CI (02/12) |
| Responsable (dueño del área) | Nicolás |

**DEF-18 · Jackson 2.15.2 (transitivo de Flyway y del SDK de Anthropic) con 7 CVE altas**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Alta |
| HU | RNF-03 |
| Pasos para reproducir | Trivy sobre pom.xml y el WAR |
| Esperado | 0 CVE altas o críticas |
| Obtenido | 7 HIGH en jackson-core y jackson-databind 2.15.2 |
| Evidencia | job seguridad (trivy.txt) |
| Estado | Cerrado |
| Causa raíz | Versión transitiva sin fijar; además el escaneo no corría (dos rutas a trivy fs y tee ocultaba el error). |
| Detectado por | Trivy en la CI, una vez corregido el paso (02/12) |
| Responsable (dueño del área) | Rodrigo |

**DEF-19 · Cualquiera podía bloquear 15 minutos la cuenta de otro (por ejemplo, la del admin) con 5 intentos fallidos**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Alta |
| HU | HU08 |
| Pasos para reproducir | Desde otra máquina, 5 logins fallidos con admin@gomarket.com.ar |
| Esperado | El admin real sigue pudiendo entrar desde su máquina |
| Obtenido | 429 para el admin durante 15 minutos (bloqueo de cuenta como denegación de servicio) |
| Evidencia | BloqueoPorIpTest · auditoría independiente (02/12) |
| Estado | Cerrado |
| Causa raíz | El bloqueo de SEC-03 contaba sólo por correo. Ahora cuenta por correo + IP y hay un tope de 20 fallos por IP para quien prueba muchas cuentas. |
| Detectado por | Auditoría independiente (02/12) |
| Responsable (dueño del área) | Iván |

**DEF-21 · Tras un reinicio se perdía el registro de la DLQ y el pedido quedaba sin forma de reprocesarse**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Crítica / Alta |
| HU | HU07 |
| Pasos para reproducir | Un mensaje de pedido llega a la DLQ → reiniciar WildFly → GET /admin/mensajeria/dlq y reprocesar |
| Esperado | El mensaje sigue listado y se puede reprocesar |
| Obtenido | Lista vacía: el buzón vivía en memoria; el pedido quedaba PENDIENTE sin vía de recuperación |
| Evidencia | BuzonMensajesMuertosJpaTest · resiliencia.sh (R3) |
| Estado | Cerrado |
| Causa raíz | El MDB de la DLQ consumía el mensaje de Artemis y lo guardaba sólo en una lista en memoria. Se persistió el buzón en H2 (V7, BuzonMensajesMuertosJpa) en la misma transacción del consumo, con el id del pedido extraído al registrar. |
| Detectado por | Auditoría independiente (03/12) |
| Responsable (dueño del área) | Folco |

**DEF-20 · La API aceptaba cuerpos de cualquier tamaño**

| Campo | Valor |
|---|---|
| Severidad / prioridad | Mayor / Media |
| HU | RNF-03 |
| Pasos para reproducir | POST /ia/interpretar con un cuerpo de 2 MB |
| Esperado | 413 sin procesar el cuerpo |
| Obtenido | 200 (se leía y procesaba todo) |
| Evidencia | TamanioMaximoFilterTest · prueba en vivo (100 KB → 413) |
| Estado | Cerrado |
| Causa raíz | Faltaba un tope de tamaño (OWASP API4). Se agregó TamanioMaximoFilter (64 KB) y max-post-size de 1 MB en Undertow. |
| Detectado por | Auditoría independiente (02/12) |
| Responsable (dueño del área) | Tomás |
