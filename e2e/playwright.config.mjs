// Escenarios críticos de punta a punta contra WildFly corriendo (./scripts/levantar.sh).
//   cd e2e && npm ci && npx playwright install chromium && npx playwright test
import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './tests',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,       // comparten servidor y catálogo: en serie, sin flaky
  workers: 1,
  retries: 0,                 // un test inestable tiene que fallar, no esconderse
  reporter: [['list'], ['html', { outputFolder: 'reporte', open: 'never' }], ['junit', { outputFile: 'reporte/junit.xml' }]],
  use: {
    baseURL: process.env.TIENDA ?? 'http://localhost:8080/ecommerce/',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    locale: 'es-AR'
  }
});
