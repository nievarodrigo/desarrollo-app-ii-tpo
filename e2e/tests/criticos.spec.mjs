// 5+ escenarios críticos de punta a punta (criterios de testing, eje A). Cada uno pasa por el
// front real, la API REST con JWT, la cola JMS y la base, sin mocks.
import { test, expect } from '@playwright/test';
import { ADMIN, CLIENTE, abrirMenuCuenta, abrirTienda, agregarPrimerProductoYComprar, avisos, ingresar } from './apoyo.mjs';

test('E2E-01 HU01: el catálogo carga y la búsqueda filtra resultados', async ({ page }) => {
  const problemas = await abrirTienda(page);
  const total = await page.locator('[data-agregar]').count();
  expect(total).toBeGreaterThan(0);
  const buscador = page.locator('#q-cabecera');
  await buscador.fill('auriculares');
  await buscador.press('Enter');
  await expect(page.locator('[data-fichas]')).not.toBeEmpty();
  await expect(page.locator('[data-agregar]').first()).toBeVisible();
  expect(problemas.filter((p) => /Content Security Policy|Refused/i.test(p))).toEqual([]);
});

test('E2E-02 HU08+HU02+HU09: cuenta nueva se registra, compra y ve el pedido en "Mis pedidos"', async ({ page }) => {
  await abrirTienda(page);
  const email = `e2e-${Date.now()}@correo.com`;
  await abrirMenuCuenta(page);
  await page.locator('[data-cuenta-accion="registro"]').first().click();
  await page.locator('#registro-nombre').fill('Cliente E2E');
  await page.locator('#registro-email').fill(email);
  await page.locator('#registro-clave').fill('clave-larga-e2e');
  await page.locator('[data-cuenta-formulario="registro"] button[type="submit"]').click();
  await expect(avisos(page).last()).toContainText('Cuenta creada');
  expect(await page.evaluate(() => sessionStorage.getItem('gomarket.tokenApi'))).toBeTruthy();

  await agregarPrimerProductoYComprar(page);
  await expect(page.locator('.carrito__confirmado')).toContainText(/Pedido (recibido|procesado)|Procesamiento pendiente/);

  await page.keyboard.press('Escape');
  await abrirMenuCuenta(page);
  await page.locator('[data-cuenta-accion="pedidos"]').click();
  await expect(page.locator('.cuenta__titulo')).toHaveText('Mis pedidos');
  await expect(page.locator('.cuenta__tabla tbody tr')).toHaveCount(1);
});

test('E2E-03 HU08 error: clave incorrecta muestra un mensaje genérico y no abre sesión', async ({ page }) => {
  await abrirTienda(page);
  // Correo descartable: los fallos no cuentan contra el bloqueo de la cuenta de demo (5 en 15 min).
  await ingresar(page, { email: `inexistente-${Date.now()}@correo.com`, clave: 'clave-equivocada' });
  await expect(page.locator('[data-cuenta-formulario="ingresar"]')).toContainText('Correo o contraseña incorrectos');
  expect(await page.evaluate(() => sessionStorage.getItem('gomarket.tokenApi'))).toBeNull();
});

test('E2E-04 HU07 BFLA: el CLIENTE no tiene panel de administración y el ADMIN sí', async ({ page }) => {
  await abrirTienda(page);
  await ingresar(page, CLIENTE);
  await expect(avisos(page).last()).toContainText('Hola de nuevo');
  await abrirMenuCuenta(page);
  await expect(page.locator('[data-cuenta-accion="admin"]')).toHaveCount(0);
  await page.locator('[data-cuenta-panel] [data-cuenta-accion="salir"]').click();

  await ingresar(page, ADMIN);
  await expect(avisos(page).last()).toContainText('Rol ADMIN');
  await abrirMenuCuenta(page);
  await page.locator('[data-cuenta-accion="admin"]').click();
  await expect(page.locator('.cuenta__titulo')).toHaveText('Panel de administración');
});

test('E2E-05 HU02 alternativo: sesión vencida al comprar pide ingresar sin perder el carrito', async ({ page }) => {
  await abrirTienda(page);
  await ingresar(page, CLIENTE);
  await expect(avisos(page).last()).toContainText('Hola de nuevo');
  // Simula el vencimiento: el servidor rechaza el token alterado con 401.
  await page.evaluate(() => sessionStorage.setItem('gomarket.tokenApi', 'token.vencido.alterado'));
  await page.reload();
  await expect(page.locator('[data-agregar]').first()).toBeVisible();
  await agregarPrimerProductoYComprar(page);
  await expect(page.locator('#ingreso-email')).toBeVisible();
  const carrito = await page.evaluate(() => Object.keys(localStorage).filter((k) => /carrito/i.test(k)).map((k) => localStorage.getItem(k)).join(''));
  expect(carrito.length).toBeGreaterThan(2);
});

test('E2E-06 HU04: la búsqueda en lenguaje natural responde (modelo o fallback de reglas)', async ({ page }) => {
  await abrirTienda(page);
  const buscador = page.locator('#q-cabecera');
  await buscador.fill('auriculares baratos hasta 300 mil');
  await buscador.press('Enter');
  await expect(page.locator('[data-fichas]')).toContainText(/audio|300/i, { timeout: 20_000 });
});

test('E2E-07 HU04 error: un dato personal frenado por la política no llega al catálogo', async ({ page }) => {
  await abrirTienda(page);
  const pedidosAlCatalogo = [];
  page.on('request', (r) => { if (r.url().includes('/productos')) pedidosAlCatalogo.push(r.url()); });
  const buscador = page.locator('#q-cabecera');
  await buscador.fill('mi tarjeta es 4111 1111 1111 1111 quiero un parlante');
  await buscador.press('Enter');
  await expect(avisos(page).last()).toContainText('sin datos personales', { timeout: 20_000 });
  await expect(page.locator('[data-fichas]')).not.toContainText('4111');
  expect(pedidosAlCatalogo.filter((u) => u.includes('4111'))).toEqual([]);
});
