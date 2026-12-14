/* (c) https://github.com/MontiCore/monticore */
// Requests of the interpreter's client managers, see BrowserInterpreterRequestService of the dashboard module.
// The interpreter waits for their results, which workers allow with synchronous requests.
const requestUrl = new URL('/umlp/api/dashboard/requests', self.location.href).href;
self.dashboardSendRequest = json => {
  try {
    const request = new XMLHttpRequest();
    request.open('POST', requestUrl, false);
    request.setRequestHeader('Content-Type', 'application/json');
    request.send(json);
    return request.status === 200 ? request.responseText : null;
  } catch {
    return null;
  }
};

const ready = (async () => {
  importScripts('dashboard-interpreter.js');
  const config = new GraalVM.Config();
  config.wasm_path = new URL('dashboard-interpreter.js.wasm', self.location.href).href;
  await GraalVM.run([], config);
})();

self.onmessage = async ({ data: { id, script } }) => {
  try {
    await ready;
    self.postMessage({ id, result: self.interpretPieChart(script) || null });
  } catch {
    self.postMessage({ id, unavailable: true });
  }
};
