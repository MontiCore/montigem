/* (c) https://github.com/MontiCore/monticore */
/**
 * A domain without npm module: consumers import its types root-relatively, and so do its own
 * types among themselves. The root {@code @dom} replaces the package {@code tsmodule.domain}.
 */
@TSModule(internal = TSModule.Style.ROOT_RELATIVE, root = "@dom")
package tsmodule.domain;

import umlp.jsweet.extension.annotation.TSModule;
