/* (c) https://github.com/MontiCore/monticore */

import {ChangeDetectionStrategy, Component, HostBinding, Input} from '@angular/core';
import { config, GemRowComponent } from '../../../../../../build/gui2java2ts/mc/fenix/arrange/GemRowComponent';

@Component({
  standalone: true,
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [...config.imports],
  selector: config.selector,
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl,
})
export class GemRow extends GemRowComponent {
  @HostBinding('style.height')
  override _height: string = 'auto';

  @HostBinding('style.width')
  override _width: string = 'auto';

  @HostBinding('style.justify-content')
  override _hAlign: string = "stretch";

  @HostBinding('style.align-content')
  @HostBinding('style.align-items')
  override _vAlign: string = "stretch";

  @HostBinding('style.row-gap')
  override _rowGap: string = "0";

  @HostBinding('style.column-gap')
  override _colGap: string = "0";

  @HostBinding('style.flex-wrap')
  @Input()
  _wrap: string = 'nowrap';

  public override get hAlign(): string {
    return this._hAlign;
  }

  public override get height(): string {
    return this.getHeight();
  }

  @Input()
  public override set height(val_$: string) {
    this._height = val_$;
  }

  @Input()
  public override set hAlign(hAlign: string) {
    if (hAlign === 'left') {
      this._hAlign = 'flex-start'
    }
    else if (hAlign === 'right') {
      this._hAlign = 'flex-end'
    }
    else {
      this._hAlign = hAlign;
    }
  }

  public override get vAlign(): string {
    return this._vAlign;
  }

  @Input()
  public override set vAlign(vAlign: string) {
    if (vAlign === 'top') {
      this._vAlign = 'flex-start'
    }
    else if (vAlign === 'bottom') {
      this._vAlign = 'flex-end'
    }
    else {
      this._vAlign = vAlign;
    }
  }

  /** Applies `hostClass` in addition to the classes that are set on the element. */
  @HostBinding('class')
  public get hostClassBinding(): string {
    return this.getHostClass() ?? '';
  }

  public ngOnInit(): void { }
}
