/* (c) https://github.com/MontiCore/monticore */

import {expect, it} from "vitest";
import {JsonListHelper} from "./JsonListHelper";

it.each([[undefined], [null], [[]]])("JsonListHelper makes an empty list of %s", async array => {
  const list = await JsonListHelper.toList(array, e => e);
  expect(await list.toArrayDeepSync()).toEqual([]);
});
