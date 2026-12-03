| Requisito | Criterio | Casos | Tests automatizados | Resultado | Evidencia | Defecto |
|---|---|---|---|---|---|---|
| HU01 | CA1 | CP-03, CP-04, CP-55, CP-62 | CatalogoServiceImplTest; Newman 00; api/GOMARKET.postman_collection.json; e2e/tests/criticos.spec.mjs (E2E-01) | ✅ pasa | CI · job backend, CI · job sistema | DEF-08, DEF-11 |
| HU01 | CA2 | CP-01, CP-02, CP-62 | CatalogoServiceImplTest; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job backend, CI · job sistema | DEF-08, DEF-11 |
| HU01 | CA3 | CP-05, CP-21, CP-37, CP-45, CP-62, CP-88 | Newman 00; ProblemasTest; Schemathesis; api/GOMARKET.postman_collection.json; manual (curl) | ✅ pasa | CI · job sistema, manual | DEF-08, DEF-11 |
| HU01 | CA4 | CP-62 | api/GOMARKET.postman_collection.json | ✅ pasa | CI · job sistema | DEF-08, DEF-11 |
| HU02 | CA1 | CP-12, CP-38, CP-47, CP-54, CP-64 | DatosJpaTest; E2E-01..06 (Playwright); E2E-02; FlujoPedidoTest; api/GOMARKET.postman_collection.json; manual (no ejecutado: fuera de alcance, ADR-014) | ✅ pasa (CP-54 sin ejecutar) | CI · job backend, CI · job sistema, manual | DEF-05, DEF-07, DEF-16 |
| HU02 | CA2 | CP-59, CP-64, CP-85 | api/GOMARKET.postman_collection.json; cliente-http.test.mjs; e2e/tests/criticos.spec.mjs (E2E-05) | ✅ pasa | CI · job frontend, CI · job sistema | DEF-05, DEF-07, DEF-16 |
| HU02 | CA3 | CP-06, CP-11, CP-23, CP-64 | LimitesDelPedidoTest; Newman (regex); PedidoServiceTest; ProblemasTest; api/GOMARKET.postman_collection.json; carrito-service.test.mjs | ✅ pasa | CI · job backend, CI · job frontend, CI · job sistema | DEF-05, DEF-07, DEF-16 |
| HU02 | CA4 | CP-10, CP-64 | Newman 02; PedidoServiceTest; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job sistema | DEF-05, DEF-07, DEF-16 |
| HU02 | CA5 | CP-27, CP-46, CP-49, CP-50 | ConsumidoresYRelayTest; DatosJpaTest | ✅ pasa | CI · job backend | DEF-05, DEF-07, DEF-16 |
| HU02 | CA6 | CP-93, CP-94 | InventarioJpaTest; InventarioJpaTest (concurrencia); ReservaDeStockTest; prueba en vivo | ✅ pasa | CI · job backend, CI · job sistema | DEF-05, DEF-07, DEF-16 |
| HU03 | CA1 | CP-24, CP-51 | DatosJpaTest; FlujoPedidoTest; RegistroDeMensajesTest | ✅ pasa | CI · job backend | DEF-09 |
| HU03 | CA2 | CP-19 | EtagsTest; Newman 02 | ✅ pasa | CI · job sistema | DEF-09 |
| HU03 | CA3 | CP-09 | FlujoPedidoTest; Newman 02 | ✅ pasa | CI · job sistema | DEF-09 |
| HU03 | CA4 | CP-28, CP-53, CP-70 | evidencias/persistencia-jpa.txt; resiliencia.sh; scripts/pruebas/resiliencia.sh (R1) | ✅ pasa | CI · job sistema | DEF-09 |
| HU04 | CA1 | CP-31, CP-44, CP-60, CP-66 | EvalSetIATest; InterpreteDeReglasTest; api/GOMARKET.postman_collection.json; e2e/tests/criticos.spec.mjs (E2E-06) | ✅ pasa | CI · job backend, CI · job sistema | DEF-04, DEF-17 |
| HU04 | CA2 | CP-32, CP-66, CP-87 | GatewayIATest; Newman 04; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job sistema | DEF-04, DEF-17 |
| HU04 | CA3 | CP-32, CP-35, CP-44, CP-66 | EvalSetIATest; GatewayIATest; LimiteDeConsultasTest; Newman 04; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job backend, CI · job sistema | DEF-04, DEF-17 |
| HU04 | CA4 | CP-29, CP-30, CP-42 | CircuitoIATest; GatewayIATest | ✅ pasa | CI · job backend | DEF-04, DEF-17 |
| HU04 | CA5 | CP-81 | ValidacionSalidaModeloTest | ✅ pasa | CI · job backend | DEF-04, DEF-17 |
| HU05 | CA1 | CP-15 | IdempotenciaPedidosTest; Newman 02 | ✅ pasa | CI · job sistema | — |
| HU05 | CA2 | CP-36, CP-48 | DatosJpaTest; Newman 02; resiliencia.sh (R1) | ✅ pasa | CI · job backend, CI · job sistema | — |
| HU05 | CA3 | CP-14, CP-16, CP-17, CP-18, CP-48 | DatosJpaTest; IdempotenciaPedidosTest; Newman 02 | ✅ pasa | CI · job backend, CI · job sistema | — |
| HU06 | CA1 | CP-39, CP-40, CP-52, CP-90 | AdaptadoresMensajeriaTest; DatosJpaTest; EventosPedidoTest | ✅ pasa | CI · job backend | — |
| HU06 | CA2 | CP-25, CP-39 | EventosPedidoTest; FlujoPedidoTest; MatrizDeTransicionesTest | ✅ pasa | CI · job backend | — |
| HU06 | CA3 | CP-13, CP-20, CP-79, CP-98 | IfMatchAtomicoTest; MatrizDeTransicionesTest; Newman 02; PedidoStateTest | ✅ pasa | CI · job backend, CI · job sistema | — |
| HU06 | CA4 | CP-41 | EventosPedidoTest | ✅ pasa | CI · job backend | — |
| HU07 | CA1 | CP-26, CP-65, CP-71 | api/GOMARKET.postman_collection.json; scripts/pruebas/resiliencia.sh (R2) | ✅ pasa | CI · job sistema | DEF-03, DEF-14, DEF-21 |
| HU07 | CA2 | CP-65, CP-83, CP-97 | BuzonMensajesMuertosJpaTest; Newman 03; ReprocesoDlqTest; api/GOMARKET.postman_collection.json; resiliencia.sh (R3) | ✅ pasa | CI · job sistema | DEF-03, DEF-14, DEF-21 |
| HU07 | CA3 | CP-08, CP-33, CP-58, CP-65, CP-86 | AutorizadorDeAccesoTest; Newman; Newman 03; api/GOMARKET.postman_collection.json; e2e/tests/criticos.spec.mjs (E2E-04) | ✅ pasa | CI · job sistema | DEF-03, DEF-14, DEF-21 |
| HU07 | CA4 | CP-43, CP-65 | GatewayIATest; Newman 03; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job sistema | DEF-03, DEF-14, DEF-21 |
| HU08 | CA1 | CP-56, CP-63, CP-91 | UsuarioJpaTest; api/GOMARKET.postman_collection.json; e2e/tests/criticos.spec.mjs (E2E-02); resiliencia.sh (R1) | ✅ pasa | CI · job sistema | DEF-02, DEF-10, DEF-15, DEF-19 |
| HU08 | CA2 | CP-63 | api/GOMARKET.postman_collection.json | ✅ pasa | CI · job sistema | DEF-02, DEF-10, DEF-15, DEF-19 |
| HU08 | CA3 | CP-07, CP-22, CP-57, CP-63 | AuthResourceTest; AuthServiceTest; CuerpoInvalidoMapperTest; Newman; Newman 05; api/GOMARKET.postman_collection.json; e2e/tests/criticos.spec.mjs (E2E-03) | ✅ pasa | CI · job sistema | DEF-02, DEF-10, DEF-15, DEF-19 |
| HU08 | CA4 | CP-07, CP-63, CP-67, CP-95 | AuthResourceTest; AuthServiceTest; BloqueoPorIpTest; Newman 05; api/GOMARKET.postman_collection.json; api/GOMARKET.postman_collection.json (carpeta 05) | ✅ pasa | CI · job backend, CI · job sistema | DEF-02, DEF-10, DEF-15, DEF-19 |
| HU08 | CA5 | CP-63, CP-80 | JwtInvalidosTest; api/GOMARKET.postman_collection.json | ✅ pasa | CI · job backend, CI · job sistema | DEF-02, DEF-10, DEF-15, DEF-19 |
| HU09 | CA1 | CP-82 | E2E-02; Newman 02 | ✅ pasa | CI · job sistema | DEF-01 |
| HU09 | CA2 | CP-92 | usuario-view.test.mjs | ✅ pasa | CI · job frontend | DEF-01 |
| HU09 | CA3 | CP-82 | E2E-02; Newman 02 | ✅ pasa | CI · job sistema | DEF-01 |
| RNF-01 | — | CP-34, CP-77, CP-78 | GitHub Actions (CI); job docker; job sistema | ✅ pasa | CI · job backend, CI · job docker, CI · job sistema | — |
| RNF-02 | — | CP-76, CP-89 | job sonarqube; pitest-maven (job backend) | ✅ pasa | CI · job backend, CI · job sonarqube | DEF-13 |
| RNF-03 | — | CP-73, CP-74, CP-75, CP-84, CP-96 | CabecerasDeSeguridadFilterTest; Newman; TamanioMaximoFilterTest; ZAP; job seguridad; prueba en vivo; scripts/pruebas/zap.sh | ✅ pasa | CI · job seguridad, CI · job sistema, CI · job zap | DEF-12, DEF-18, DEF-20 |
| RNF-04 | — | CP-61 | e2e/tests/accesibilidad.spec.mjs | ✅ pasa | CI · job sistema | DEF-06 |
| RNF-05 | — | CP-68, CP-69 | scripts/pruebas/contrato.sh | ✅ pasa | CI · job sistema | — |

**Huecos: 0** — todo criterio de HU y todo RNF tiene al menos un caso. **Casos o defectos sin vínculo a una HU o RNF: 0**. El resultado de cada fila sale de sus casos ejecutados: los automáticos corren en la CI, que falla si cualquier test o aserción falla, así que un run en verde implica que todos pasaron (detalle por test en los artefactos `reportes-backend`, `reportes-sistema` y `reportes-seguridad`). Los manuales ejecutados se registran en la especificación. Un caso sin ejecutar no cuenta como pasado.


**Requisitos no funcionales (vínculo de los casos transversales):**

| Id | Requisito |
|---|---|
| RNF-01 | Entrega reproducible: arranque con un comando, Docker y pipeline ≤ 15 min |
| RNF-02 | Calidad de código: Quality Gate y mutation testing |
| RNF-03 | Seguridad de la plataforma: ZAP, secretos, dependencias, cabeceras y tamaño de cuerpo |
| RNF-04 | Accesibilidad WCAG 2.2 AA y responsive (360/768/1280 px) |
| RNF-05 | Contrato de la API conforme al OpenAPI |
