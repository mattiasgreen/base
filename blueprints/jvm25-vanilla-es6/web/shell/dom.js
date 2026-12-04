/**
 * Imperative DOM shell: centralizes DOM ID contracts and safe text rendering.
 */

export const DOM_IDS = Object.freeze({
  APP_ROOT: 'app-root',
  STATUS_BANNER: 'status-banner',
  BTN_REFRESH: 'btn-refresh',
});

/**
 * @param {string} id
 * @return {?Element}
 */
export function byId(id) {
  return document.getElementById(id);
}

/**
 * @param {string} raw
 * @return {string}
 */
export function escapeHtml(raw) {
  return raw
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}
