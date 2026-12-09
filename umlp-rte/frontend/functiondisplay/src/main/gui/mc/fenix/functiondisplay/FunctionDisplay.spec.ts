/* (c) https://github.com/MontiCore/monticore */

import { FunctionDisplay } from "./FunctionDisplay";

/**
 * Tests the logic of FunctionDisplay that does not need a rendered SVG: the box budget of the
 * drawing depth (DR11), the announcement of hidden sub-functions and states, the bounded update
 * rate of live data, and the topology signature that separates a new layout from a value update.
 */
describe("FunctionDisplay", () => {
  /** A function of the display model. Lists are plain arrays, as after preloading. */
  function fn(name: string, sub: any[] = [], options: { in?: any[]; out?: any[]; states?: string[] } = {}): any {
    return {
      getName: () => name,
      getSubFunctionList: () => sub,
      getInList: () => options.in ?? [],
      getOutList: () => options.out ?? [],
      getStateLabelsList: () => options.states ?? [],
    };
  }

  function port(name: string, visible = true, lineStyle = "solid"): any {
    return {
      getName: () => name,
      getChannel4Display: () => ({ isVisible: () => visible, getLineStyle: () => lineStyle }),
    };
  }

  function children(count: number, prefix = "f", sub: () => any[] = () => []): any[] {
    return Array.from({ length: count }, (_, i) => fn(prefix + i, sub()));
  }

  /** The component without Angular: the logic under test only needs its methods. */
  function display(): any {
    const component: any = Object.create(FunctionDisplay.prototype);
    component.listCache = new Map();
    component.lastDataProcessedMs = 0;
    return component;
  }

  /** Display data have a wrapper node, whose single child is the displayed root. */
  const depthOf = (root: any): number => display().maxDepthFor(fn("wrapper", [root]));

  describe("drawing depth", () => {
    it("draws a small structure completely", () => {
      expect(depthOf(fn("root", children(3)))).toBe(1);
      expect(depthOf(fn("root", children(3, "f", () => children(2))))).toBe(2);
    });

    it("draws all levels of a chain", () => {
      const chain = fn("f1", [fn("f2", [fn("f3", [fn("f4", [fn("f5", [fn("f6")])])])])]);
      expect(depthOf(chain)).toBe(5);
    });

    it("draws a level that exactly fills the budget of 24 boxes", () => {
      expect(depthOf(fn("root", children(3, "f", () => children(6))))).toBe(2);
      expect(depthOf(fn("root", children(23)))).toBe(1);
    });

    it("cuts off the level that exceeds the budget", () => {
      expect(depthOf(fn("root", children(5, "f", () => children(5))))).toBe(1);
    });

    it("draws at least the direct sub-functions", () => {
      expect(depthOf(fn("root", children(30)))).toBe(1);
      expect(depthOf(fn("leaf"))).toBe(1);
    });

    it("skips missing sub-functions", () => {
      expect(depthOf(fn("root", [null, fn("f"), null]))).toBe(1);
    });

    it("counts the sub-functions below the drawn depth", () => {
      const component = display();
      component.getTransformedPorts = () => [];
      const cut = component.funk2elkfunk(fn("unit", children(4)), -1);
      expect(cut.hiddenSubFunctions).toBe(4);
      expect(cut.parts).toEqual([]);
    });
  });

  describe("resolved lists", () => {
    it("reads arrays, cached lists, and missing lists", () => {
      const component = display();
      const cachedOwner = { getInList: async () => ["not read"] };
      component.setCachedList(cachedOwner, "In", ["a"]);
      expect(component.getCachedList(fn("f", [], { in: ["x"] }), "In")).toEqual(["x"]);
      expect(component.getCachedList(cachedOwner, "In")).toEqual(["a"]);
      expect(component.getCachedList({ getInList: async () => ["b"] }, "In")).toEqual([]);
      expect(component.getCachedList({}, "In")).toEqual([]);
      expect(component.getCachedList(null, "In")).toEqual([]);
    });

    it("resolves async getters once per owner and list", async () => {
      const component = display();
      let calls = 0;
      const owner = { getOutList: async () => { calls++; return ["p"]; } };
      expect(await component.resolveList(owner, "Out")).toEqual(["p"]);
      expect(await component.resolveList(owner, "Out")).toEqual(["p"]);
      expect(component.getCachedList(owner, "Out")).toEqual(["p"]);
      expect(calls).toBe(1);
    });
  });

  describe("state labels", () => {
    function labels(states: string[], node: any): string[] {
      const created: any[] = [];
      vi.stubGlobal("document", {
        createElementNS: () => {
          const element: any = {
            style: { cssText: "", setProperty: () => undefined },
            setAttribute: () => undefined,
            textContent: "",
          };
          created.push(element);
          return element;
        },
      });
      display().drawStateLabels({ appendChild: () => undefined }, node, states);
      vi.unstubAllGlobals();
      return created.map((element) => element.textContent);
    }

    // the name takes 18 px and the bottom margin 6 px, every further line 14 px
    const heightFor = (lines: number) => 24 + lines * 14;

    it("shows all labels that fit", () => {
      expect(labels(["a", "b"], { height: heightFor(2) })).toEqual(["a", "b"]);
    });

    it("announces the labels that do not fit instead of dropping them", () => {
      expect(labels(["a", "b", "c", "d"], { height: heightFor(3) })).toEqual(["a", "b", "+2 more states"]);
      expect(labels(["a", "b", "c"], { height: heightFor(2) })).toEqual(["a", "+2 more states"]);
    });

    it("uses the singular for one hidden state", () => {
      expect(labels(["a"], { height: heightFor(0) })).toEqual(["+1 more state"]);
    });

    it("announces hidden sub-functions in the last line", () => {
      expect(labels(["a"], { height: heightFor(2), hiddenSubFunctions: 4 }))
        .toEqual(["a", "▸ 4 sub-functions (zoom in to see)"]);
      expect(labels([], { height: heightFor(2), hiddenSubFunctions: 1 }))
        .toEqual(["▸ 1 sub-function (zoom in to see)"]);
    });
  });

  describe("live data", () => {
    let component: any;
    let processed: any[];

    beforeEach(() => {
      vi.useFakeTimers();
      vi.setSystemTime(1_000_000);
      vi.spyOn(Object.getPrototypeOf(FunctionDisplay.prototype), "setData").mockImplementation(() => undefined);
      processed = [];
      component = display();
      component.processData = (data: any) => processed.push(data);
    });

    afterEach(() => {
      vi.useRealTimers();
      vi.restoreAllMocks();
    });

    it("processes the first data without waiting", () => {
      component.setData("a");
      vi.advanceTimersByTime(0);
      expect(processed).toEqual(["a"]);
    });

    it("applies only the newest data of a burst", () => {
      component.setData("a");
      component.setData("b");
      component.setData("c");
      vi.advanceTimersByTime(0);
      expect(processed).toEqual(["c"]);
    });

    it("applies data at most four times per second", () => {
      component.setData("a");
      vi.advanceTimersByTime(0);
      for (let i = 0; i < 100; i++) {
        component.setData("value" + i);
        vi.advanceTimersByTime(10);
      }
      expect(processed).toHaveLength(5);
      expect(processed.at(-1)).toBe("value99");
      vi.advanceTimersByTime(250);
      expect(processed.at(-1)).toBe("value99");
    });

    it("waits for the rest of the interval", () => {
      component.setData("a");
      vi.advanceTimersByTime(0);
      component.setData("b");
      vi.advanceTimersByTime(249);
      expect(processed).toEqual(["a"]);
      vi.advanceTimersByTime(1);
      expect(processed).toEqual(["a", "b"]);
    });

    it("ignores missing and unchanged data", () => {
      component.setData(null);
      vi.advanceTimersByTime(0);
      expect(processed).toEqual([]);

      component.setData("a");
      vi.advanceTimersByTime(250);
      component.setData("a");
      vi.advanceTimersByTime(250);
      expect(processed).toEqual(["a"]);
    });
  });

  describe("topology signature", () => {
    const signature = (funk: any): string => display().getTopologySignature(funk);

    it("does not depend on values", () => {
      const before = fn("root", [fn("unit", [], { states: ["p = 1 bar"] })], { in: [port("a")] });
      const after = fn("root", [fn("unit", [], { states: ["p = 2 bar"] })], { in: [port("a")] });
      expect(signature(after)).toBe(signature(before));
    });

    it("changes with functions and ports", () => {
      const base = signature(fn("root", [fn("unit")], { in: [port("a")] }));
      expect(signature(fn("other", [fn("unit")], { in: [port("a")] }))).not.toBe(base);
      expect(signature(fn("root", [fn("other")], { in: [port("a")] }))).not.toBe(base);
      expect(signature(fn("root", [fn("unit")], { in: [port("b")] }))).not.toBe(base);
      expect(signature(fn("root", [fn("unit")], { out: [port("a")] }))).not.toBe(base);
    });

    it("changes when a flow filter hides a channel", () => {
      expect(signature(fn("root", [], { in: [port("a", false)] })))
        .not.toBe(signature(fn("root", [], { in: [port("a", true)] })));
    });

    it("changes with the line style of a channel", () => {
      expect(signature(fn("root", [], { in: [port("a", true, "double")] })))
        .not.toBe(signature(fn("root", [], { in: [port("a", true, "dashed")] })));
    });

    it("changes with the number of state labels", () => {
      expect(signature(fn("root", [], { states: ["a", "b"] })))
        .not.toBe(signature(fn("root", [], { states: ["a"] })));
    });

    it("is empty without data", () => {
      expect(signature(null)).toBe("");
    });
  });
});
