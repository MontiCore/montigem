/* (c) https://github.com/MontiCore/monticore */

import { Component, HostBinding } from '@angular/core';
import {
  config,
  GemBreadcrumbListComponent,
} from '../../../../../../build/gui2java2ts/mc/fenix/navigation/GemBreadcrumbListComponent';
import { MatIconModule } from '@angular/material/icon';

@Component({
  standalone: true,
  imports: [...config.imports, MatIconModule],
  selector: config.selector,
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl,
})
export class GemBreadcrumbList extends GemBreadcrumbListComponent {
  @HostBinding('style.width')
  get _hostWidth(): string {
    return this.width || 'auto';
  }

  @HostBinding('style.height')
  get _hostHeight(): string {
    return this.height || '100%';
  }
}
