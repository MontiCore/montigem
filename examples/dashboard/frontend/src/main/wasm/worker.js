/* (c) https://github.com/MontiCore/monticore */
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
