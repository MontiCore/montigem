/* (c) https://github.com/MontiCore/monticore */

import { Component } from '@angular/core';
import {
  config,
  GemBreadcrumbItemComponent,
} from '../../../../../../build/gui2java2ts/mc/fenix/navigation/GemBreadcrumbItemComponent';
import { MatIconModule } from '@angular/material/icon';

@Component({
  standalone: true,
  imports: [...config.imports, MatIconModule],
  selector: config.selector,
  styles: [`:host { display: flex; width: 100%; }`],
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl,
})
export class GemBreadcrumbItem extends GemBreadcrumbItemComponent {
  public navigateOrAct(): void {
    this.leftClick.emit();
  }
}
