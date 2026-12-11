/* (c) https://github.com/MontiCore/monticore */
/**
 * A library: consumers import its types from the module {@code @test/lib},
 * its own types import each other file-relatively (default).
 */
@TSModule("@test/lib")
package tsmodule.lib;

import umlp.jsweet.extension.annotation.TSModule;
