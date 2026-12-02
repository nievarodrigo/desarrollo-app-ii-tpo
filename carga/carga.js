// Prueba de carga de GOMARKET (criterios de testing, eje C):
// 50 usuarios virtuales concurrentes durante 5 minutos sobre los 3 endpoints críticos.
// Umbrales: p95 < 500 ms y tasa de error < 1 % (si no se cumplen, k6 sale con código ≠ 0).
//
//   k6 run carga/carga.js                       # completa: 50 VU × 5 min
//   k6 run -e DURACION=30s -e VUS=10 carga/carga.js   # humo (la usa la CI)
//
// Endpoints críticos:
//   1. GET  /productos       búsqueda del catálogo (la operación más frecuente)
//   2. POST /pedidos         compra (REST + Idempotency-Key + outbox + cola JMS)
//   3. GET  /pedidos/{id}    seguimiento del pedido (con ETag)
// Cada compra se cancela al final: el stock se descuenta de verdad (V6) y la cancelación lo devuelve,
// así 5 minutos de carga no agotan el catálogo (y de paso se ejerce la reserva y la liberación).
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.1.0/index.js';

const BASE = __ENV.BASE ?? 'http://localhost:8080/ecommerce/api/v1';
const VUS = Number(__ENV.VUS ?? 50);
const DURACION = __ENV.DURACION ?? '5m';

const tBuscar = new Trend('t_buscar_productos', true);
const tComprar = new Trend('t_crear_pedido', true);
const tConsultar = new Trend('t_consultar_pedido', true);
const tCancelar = new Trend('t_cancelar_pedido', true);

export const options = {
  scenarios: {
    compradores: { executor: 'constant-vus', vus: VUS, duration: DURACION },
  },
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
    t_buscar_productos: ['p(95)<500'],
    t_crear_pedido: ['p(95)<500'],
    t_consultar_pedido: ['p(95)<500'],
    t_cancelar_pedido: ['p(95)<500'],
    checks: ['rate>0.99'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

const BUSQUEDAS = [
  'categoria=audio&soloStock=true&orden=precio-asc',
  'q=notebook',
  'categoria=hogar&precioMax=200000',
  'orden=rating',
  'q=auriculares&soloStock=true',
];

// Un login por corrida (PBKDF2 es lento a propósito): el token de 15 min alcanza para 5 min de prueba.
export function setup() {
  const r = http.post(`${BASE}/auth/login`, JSON.stringify({ email: 'cliente@gomarket.com.ar', clave: 'cliente123' }),
    { headers: { 'Content-Type': 'application/json' } });
  if (r.status !== 200) throw new Error(`login falló: ${r.status} ${r.body}`);
  const productos = http.get(`${BASE}/productos?soloStock=true`).json('items').map((p) => p.id);
  return { token: r.json('token'), productos };
}

export default function ({ token, productos }) {
  const auth = { Authorization: `Bearer ${token}` };

  const busqueda = http.get(`${BASE}/productos?${BUSQUEDAS[__ITER % BUSQUEDAS.length]}`, { tags: { endpoint: 'GET /productos' } });
  tBuscar.add(busqueda.timings.duration);
  check(busqueda, { 'búsqueda 200': (r) => r.status === 200 });

  const id = productos[(__VU * 7 + __ITER) % productos.length];
  const compra = http.post(`${BASE}/pedidos`, JSON.stringify({ items: [{ idProducto: id, cantidad: 1 }] }), {
    headers: { ...auth, 'Content-Type': 'application/json', 'Idempotency-Key': `k6-${__VU}-${__ITER}-${Date.now()}` },
    tags: { endpoint: 'POST /pedidos' },
  });
  tComprar.add(compra.timings.duration);
  check(compra, { 'compra 202': (r) => r.status === 202 });

  if (compra.status === 202) {
    const consulta = http.get(`${BASE}/pedidos/${compra.json('id')}`, { headers: auth, tags: { endpoint: 'GET /pedidos/{id}' } });
    tConsultar.add(consulta.timings.duration);
    check(consulta, { 'consulta 200': (r) => r.status === 200 });
    const cancelacion = http.post(`${BASE}/pedidos/${compra.json('id')}/cancelar`, null, { headers: auth, tags: { endpoint: 'POST /pedidos/{id}/cancelar' } });
    tCancelar.add(cancelacion.timings.duration);
    check(cancelacion, { 'cancelación 200': (r) => r.status === 200 });
  }
  sleep(1); // ritmo humano: ~1 operación compuesta por segundo por usuario
}

export function handleSummary(data) {
  return {
    stdout: textSummary(data, { indent: ' ', enableColors: false }),
    'carga/resultado.json': JSON.stringify(data, null, 2),
  };
}
