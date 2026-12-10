/* (c) https://github.com/MontiCore/monticore */

import {afterEach, describe, expect, it, vi} from "vitest";
import {AsyncList} from "../javautil/AsyncList";
import {GeneralErrorCollector} from "./GeneralErrorCollector";

describe("GeneralErrorCollector", () => {
  afterEach(() => {
    GeneralErrorCollector.initMe(null);
    vi.restoreAllMocks();
  });

  it("makes concurrent callers wait for a single initialized collector", async () => {
    const observers = await new AsyncList().__AsyncListConstructor();
    let finishInitialization!: () => void;
    const initialize = vi.spyOn(AsyncList.prototype, "__AsyncListConstructor").mockImplementation(() =>
      new Promise(resolve => { finishInitialization = () => resolve(observers); })
    );

    const first = GeneralErrorCollector.getInstance();
    const secondReady = vi.fn();
    const second = GeneralErrorCollector.getInstance().then(secondReady);
    await Promise.resolve();
    expect(secondReady).not.toHaveBeenCalled();

    finishInitialization();
    await second;
    expect(secondReady).toHaveBeenCalledWith(await first);
    expect(initialize).toHaveBeenCalledTimes(1);
  });

  it("waits for observers when reporting a sync error", async () => {
    const notifySyncError = vi.fn().mockRejectedValue(new Error("observer failed"));
    GeneralErrorCollector.initMe(new GeneralErrorCollector());
    await GeneralErrorCollector.addErrorObserver({
      notifyConnectionError: vi.fn(),
      notifyServerError: vi.fn(),
      notifySyncError
    });

    await expect(GeneralErrorCollector.reportSyncError()).rejects.toThrow("observer failed");
    expect(notifySyncError).toHaveBeenCalledExactlyOnceWith("Sync error!");
  });
});
