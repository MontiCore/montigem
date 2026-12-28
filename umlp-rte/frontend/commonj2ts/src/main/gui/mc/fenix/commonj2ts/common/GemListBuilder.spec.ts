/* (c) https://github.com/MontiCore/monticore */

import {describe, expect, it} from "vitest";
import {AsyncList} from "../javautil/AsyncList";
import {GemListBuilder} from "./GemListBuilder";

describe("GemListBuilder", () => {
  it("keeps the order of ids and builders", async () => {
    const elementBuilder = (gemId: number) => {
      let built = false;
      return {getGemId: () => gemId, isBuildFinished: () => built, build: async () => { built = true; }};
    };
    const builder = elementBuilder(2);
    const elements: any[] = [3, builder, 1, elementBuilder(4)];
    const list: GemListBuilder<any> = new (GemListBuilder as any)();

    await list._internal_add(0, await new AsyncList<any>().__AsyncListConstructor(elements));
    await list._internal_add(1, await new AsyncList<number>().__AsyncListConstructor([5, 6]));
    await list.build();

    expect(await (await list.getIDs()).toArrayDeepSync()).toEqual([3, 5, 6, 2, 1, 4]);
    expect(builder.isBuildFinished()).toBe(true);
  });
});
