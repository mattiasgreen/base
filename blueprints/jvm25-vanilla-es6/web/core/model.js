/**
 * Pure MVU Functional Core (zero DOM, zero fetch, zero window/localStorage).
 */

/** @typedef {{ kind: string, summary: (string|undefined), message: (string|undefined) }} */
export let RemoteStatus;

/** @typedef {{ status: !RemoteStatus }} */
export let AppModel;

/** @typedef {{ kind: string, summary: (string|undefined), message: (string|undefined) }} */
export let AppMsg;

/** @typedef {{ kind: string }} */
export let AppEffect;

/**
 * @return {!AppModel}
 */
export function initialModel() {
  return { status: { kind: 'not_asked', summary: undefined, message: undefined } };
}

/**
 * Pure MVU transition: (model, msg) -> { model, effects }.
 *
 * @param {!AppModel} model
 * @param {!AppMsg} msg
 * @return {{ model: !AppModel, effects: !Array<!AppEffect> }}
 */
export function update(model, msg) {
  switch (msg.kind) {
    case 'request_refresh':
      return {
        model: { status: { kind: 'loading', summary: undefined, message: undefined } },
        effects: [{ kind: 'fetch_status' }],
      };
    case 'refresh_succeeded':
      return {
        model: { status: { kind: 'success', summary: msg.summary || '', message: undefined } },
        effects: [],
      };
    case 'refresh_failed':
      return {
        model: { status: { kind: 'failure', summary: undefined, message: msg.message || '' } },
        effects: [],
      };
    default:
      return { model, effects: [] };
  }
}

/**
 * Pure view-state projection from Model.
 *
 * @param {!AppModel} model
 * @return {string}
 */
export function statusText(model) {
  switch (model.status.kind) {
    case 'not_asked':
      return 'Idle';
    case 'loading':
      return 'Loading...';
    case 'success':
      return model.status.summary || '';
    case 'failure':
      return 'Error: ' + (model.status.message || '');
    default:
      return 'Unknown';
  }
}
