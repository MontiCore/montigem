/* (c) https://github.com/MontiCore/monticore */
import {IUMLPList} from "../common/IUMLPList";
import {AsyncList} from "../javautil/AsyncList";

export class JsonListHelper {

  /** @return a new, mutable list of the converted elements of the array, empty if there is no array */
  public static toList<T>(array: Array<any> | null | undefined, converter: (e: any) => T): Promise<IUMLPList<T>> {
    // map copies: AsyncList adopts the array it is given
    return new AsyncList<T>().__AsyncListConstructor((array ?? []).map(e => converter(e)));
  }
}

JsonListHelper["__class"] = "umlp.backendrte.common.JsonListHelper";
