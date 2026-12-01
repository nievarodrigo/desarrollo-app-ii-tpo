import { expect } from '@playwright/test';

export const CLIENTE = { email: 'cliente@gomarket.com.ar', clave: 'cliente123' };
export const ADMIN = { email: 'admin@gomarket.com.ar', clave: 'admin123' };

/** Página limpia: sin carrito, sesión ni token de una corrida anterior. Junta violaciones de CSP y errores. */
export async function abrirTienda(page) {
  const problemas = [];
  page.on('console', (m) => { if (m.type() === 'error') problemas.push(m.text()); });
  page.on('pageerror', (e) => problemas.push(String(e)));
  await page.goto('./');
  await page.evaluate(() => { localStorage.clear(); sessionStorage.clear(); });
  await page.goto('./');
  await expect(page.locator('[data-agregar]').first()).toBeVisible();
  return problemas;
}

export async function abrirMenuCuenta(page) {
  await page.locator('[data-cuenta-boton]').click();
}

export async function ingresar(page, { email, clave }) {
  await abrirMenuCuenta(page);
  await page.locator('[data-cuenta-accion="ingresar"]').first().click();
  await page.locator('#ingreso-email').fill(email);
  await page.locator('#ingreso-clave').fill(clave);
  await page.locator('[data-cuenta-formulario="ingresar"] button[type="submit"]').click();
}

export async function agregarPrimerProductoYComprar(page) {
  await page.locator('[data-agregar]:not([disabled])').first().click();
  await page.locator('[data-abrir-carrito]').first().click();
  await page.locator('[data-checkout]').click();
}

export const avisos = (page) => page.locator('.aviso__mensaje');
