// Accesibilidad (WCAG 2.2 AA con axe) y responsive a 360, 768 y 1280 px (criterios de testing, eje A).
import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';
import { abrirTienda } from './apoyo.mjs';

for (const ancho of [360, 768, 1280]) {
  test(`A11Y-${ancho}: sin violaciones críticas/serias de WCAG 2.2 AA y sin scroll horizontal`, async ({ page }) => {
    await page.emulateMedia({ reducedMotion: 'reduce' }); // axe mide colores finales, no la mitad del fade de entrada
    await page.setViewportSize({ width: ancho, height: 900 });
    await abrirTienda(page);
    const scrollHorizontal = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(scrollHorizontal, 'la página no se desborda a lo ancho').toBeLessThanOrEqual(1);

    const resultado = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
      .analyze();
    const graves = resultado.violations.filter((v) => ['critical', 'serious'].includes(v.impact));
    test.info().annotations.push({ type: 'axe', description: `${resultado.violations.length} violaciones (graves: ${graves.length})` });
    expect(graves.map((v) => `${v.id}: ${v.nodes.length} nodo(s)`)).toEqual([]);
  });
}
