import { test } from 'node:test';
import assert from 'node:assert/strict';
import { pareceDatoPersonal } from '../../main/webapp/assets/js/compartido/datos-personales.js';

test('detecta números de tarjeta con o sin separadores', () => {
  assert.equal(pareceDatoPersonal('mi tarjeta es 4111 1111 1111 1111 quiero un parlante'), true);
  assert.equal(pareceDatoPersonal('4111-1111-1111-1111'), true);
  assert.equal(pareceDatoPersonal('pago con 4111111111111111'), true);
});

test('detecta correos', () => {
  assert.equal(pareceDatoPersonal('mandalo a juan.perez@correo.com'), true);
});

test('no confunde búsquedas normales con datos personales', () => {
  assert.equal(pareceDatoPersonal('auriculares baratos hasta 50 mil'), false);
  assert.equal(pareceDatoPersonal('monitor 27 pulgadas hasta 300000'), false);
  assert.equal(pareceDatoPersonal('cable usb 2 metros'), false);
  assert.equal(pareceDatoPersonal(''), false);
});
