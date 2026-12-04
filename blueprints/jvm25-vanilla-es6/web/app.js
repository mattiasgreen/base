import { AppModel, AppMsg, initialModel, statusText, update } from './core/model.js';
import { DOM_IDS, byId } from './shell/dom.js';

/** @type {!AppModel} */
let currentModel = initialModel();

/**
 * @param {!AppModel} model
 */
function render(model) {
  const banner = byId(DOM_IDS.STATUS_BANNER);
  if (banner) {
    banner.textContent = statusText(model);
  }
}

/**
 * @param {!AppMsg} msg
 */
function dispatch(msg) {
  const transition = update(currentModel, msg);
  currentModel = transition.model;
  render(currentModel);
  for (const effect of transition.effects) {
    if (effect.kind === 'fetch_status') {
      dispatch({ kind: 'refresh_succeeded', summary: 'Ready', message: undefined });
    }
  }
}

function init() {
  render(currentModel);
  const btn = byId(DOM_IDS.BTN_REFRESH);
  if (btn) {
    btn.addEventListener('click', () => dispatch({ kind: 'request_refresh', summary: undefined, message: undefined }));
  }
}

init();
