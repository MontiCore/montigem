/* (c) https://github.com/MontiCore/monticore */

type PendingInterpretation = {
  resolve: (result: string | null) => void;
  timer: ReturnType<typeof setTimeout>;
};

export function installDashboardPieChartInterpreter(): void {
  const assets = new URL('assets/dashboard-wasm/', document.baseURI);
  const pending = new Map<number, PendingInterpretation>();
  let nextId = 0;
  let worker: Worker | undefined;
  let workerReady: Promise<Worker | undefined> | undefined;
  let disabled = false;

  function disableWorker(): void {
    disabled = true;
    worker?.terminate();
    for (const { resolve, timer } of pending.values()) {
      clearTimeout(timer);
      resolve(null);
    }
    pending.clear();
  }

  async function startWorker(): Promise<Worker | undefined> {
    if (typeof Worker === 'undefined' || typeof WebAssembly === 'undefined') {
      return undefined;
    }
    try {
      const response = await fetch(new URL('enabled.json', assets), { signal: AbortSignal.timeout(3000) });
      if (!response.ok || !(await response.json()).enabled) {
        return undefined;
      }
      worker = new Worker(new URL('worker.js', assets));
      worker.onerror = disableWorker;
      worker.onmessage = ({ data }) => {
        if (data.unavailable) {
          disableWorker();
          return;
        }
        const request = pending.get(data.id);
        if (request) {
          clearTimeout(request.timer);
          pending.delete(data.id);
          request.resolve(data.result);
        }
      };
      return worker;
    } catch {
      return undefined;
    }
  }

  const browser = globalThis as typeof globalThis & {
    dashboardPieChartInterpreter?: (script: string) => Promise<string | null>;
  };
  browser.dashboardPieChartInterpreter = async script => {
    const activeWorker = await (workerReady ??= startWorker());
    if (!activeWorker || disabled) {
      return null;
    }
    return new Promise(resolve => {
      const id = nextId++;
      pending.set(id, { resolve, timer: setTimeout(disableWorker, 15000) });
      activeWorker.postMessage({ id, script });
    });
  };
}
