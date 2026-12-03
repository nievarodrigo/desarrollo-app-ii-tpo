# GOMARKET · Entrega final (viernes 04/12/2026) · Grupo 5

**QA responsable: Nicolás Massimino.**

Se evalúa con el documento *Criterios de Testing* de la Clase 15: condiciones G1 a G9 (eliminatorias) y ejes A a E con sus umbrales.

## Qué hay en esta carpeta

| Archivo | Qué es |
|---|---|
| `pdf/Clase15_Grupo5_Ecommerce_Testing.pdf` | **Entregable del QA** (ISO 29119-3): plan y riesgos, HU en Gherkin, matriz, 98 casos, ejecución, 21 defectos, seguridad, IA y lecciones |
| `pdf/01_Documento_Final_GOMARKET.pdf` | Documento final consolidado: arquitectura, componentes, decisiones, patrones, integración, aprendizajes, trabajo futuro y reflexión |
| `pdf/02_Declaracion_Uso_IA_GOMARKET.pdf` | Declaración de uso de IA (G8) |
| `pdf/03_Manual_de_Usuario_GOMARKET.pdf` | Manual de usuario (lo usa el docente para elegir una tarea al azar) |
| `pdf/04_ADR_015-016_GOMARKET.pdf` | Decisiones de la entrega final |
| Tablero Trello del grupo (`https://trello.com/b/CJeNfB8i`, público) | Gestión del proyecto (la rúbrica acepta "Jira o equivalente"): una tarjeta por cada uno de los 98 casos (listas «Casos de prueba · pasan / no ejecutados») y de los 21 defectos (listas «Defectos · abiertos / cerrados»), con HU, estado, evidencia y el integrante responsable asignado según su rol |
| `jira/casos-de-prueba.csv` · `jira/defectos.csv` | Los mismos casos y defectos en CSV, por si se pide importarlos en Jira |
| `evidencias/` | Carga k6 (50 VU × 5 min), resiliencia (kill -9 + DLQ), Quality Gate de Sonar, ZAP, gitleaks, eval set de IA con el modelo local. Trivy: reporte en los artefactos del run (`reportes-seguridad/trivy.txt`) |
| `casos.py` | Fuente única de casos y defectos: genera la matriz, la especificación, el registro y los CSV |

Los fuentes en Markdown están al lado de cada PDF. Para regenerarlos: `python3 entrega-final/casos.py && python3 scripts/docs/md_a_pdf.py --final`.

## Condiciones G1–G9

| Cód. | Condición | Estado | Cómo se verifica |
|---|---|---|---|
| G1 | Build reproducible desde cero, un comando, ≤ 15 min | ✅ | `./scripts/levantar.sh` (README, primera sección). Medido en limpio: 136 s. La CI lo corre en el job `sistema`, sin WildFly ni `setup-java` (la imagen trae Java 25). Alternativa: `docker compose up --build` |
| G2 | Tag `v1.0-final` en `main` antes de las 08:00 del 04/12 | ✅ | Merge de `entrega-final` a `main` por PR (#7 y #8) y tag anotado `v1.0-final` sobre `main` |
| G3 | CI en verde (compila, todos los tests y análisis estático) sobre el tag | ✅ | 7 jobs en paralelo; run 47157859326 del 03/12 sobre el commit 641aa78, el mismo código del tag: 7/7 jobs en 7 min 14 s. El run del tag se ve en GitHub Actions. La alerta intermitente de ZAP se resolvió de raíz (DEF-17) |
| G4 | Plan, matriz, informe de ejecución y registro de defectos en Teams | ⏳ **equipo** | Subir `pdf/Clase15_Grupo5_Ecommerce_Testing.pdf` (contiene los cuatro) y el resto de `pdf/` |
| G5 | Tablero al día (Jira o equivalente): cada caso y defecto con estado real, responsable y vínculo a la HU | ✅ | Trello del grupo (público): 98 casos y 21 defectos, cada tarjeta con estado real, HU y el integrante responsable asignado según los roles (Líder Rodrigo · Back Iván · Front Tomás · Datos Folco · QA Nicolás) |
| G6 | Sin secretos en el historial | ✅ | gitleaks sobre todos los commits en la CI: 0 hallazgos (5 falsos positivos justificados en `.gitleaksignore`) |
| G7 | Demo en vivo del flujo principal | ✅ preparado | Registro → búsqueda (también con IA) → compra → Mis pedidos → confirmación ADMIN → kill -9 del broker |
| G8 | Declaración de uso de IA completa | ✅ | `pdf/02_Declaracion_Uso_IA_GOMARKET.pdf`: incluye el diseño (06/11), la 2.ª entrega, el 3.er checkpoint y la entrega final |
| G9 | Informe honesto | ✅ | Los 21 defectos están registrados con causa raíz, incluidos los que encontró nuestra propia auditoría (DEF-19, DEF-20) y la mutación que al principio ningún test detectaba |

## Para la defensa

- Cualquier integrante puede tener que responder sobre cualquier test o defecto. Los responsables de casos y defectos siguen los roles del equipo (Anexo C del documento final): cada uno conduce y explica los de su área.
- La cátedra puede introducir un cambio en el código y pedir que se corra la suite: lo ensayamos con 8 mutaciones manuales y todas hacen fallar al menos un test (informe, sección 5.3).
- Comandos de la demo: README → «Arranque rápido» y `scripts/pruebas/`.
