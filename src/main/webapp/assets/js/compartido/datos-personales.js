/**
 * Detecta datos personales en lo que escribe el usuario en el buscador: números de tarjeta
 * (13 a 19 dígitos, con o sin espacios o guiones) y correos. Lo que da `true` no se busca:
 * ni se manda al catálogo, ni queda como filtro, ni viaja en la URL de /productos.
 * El gateway de IA tiene su propia política en el servidor; esto cubre el caso en que el
 * gateway no responde (por ejemplo, 429 por el límite de consultas) y la tienda cae a la
 * búsqueda común.
 */
const TARJETA = /(?:\d[ -]?){12,18}\d/;
const CORREO = /[^\s@]+@[^\s@]+\.[^\s@]+/;

/** @param {string} texto */
export function pareceDatoPersonal(texto) {
  const t = String(texto ?? '');
  return TARJETA.test(t) || CORREO.test(t);
}
