/* (c) https://github.com/MontiCore/monticore */

import {Component, inject, OnDestroy, OnInit} from '@angular/core';
import {NavigationEnd, Router} from '@angular/router';
import {Subscription} from 'rxjs';
import {filter} from 'rxjs/operators';
import {
  config,
  GemBreadcrumbItemComponent,
} from '../../../../../../build/gui2java2ts/mc/fenix/navigation/GemBreadcrumbItemComponent';
import {MatIconModule} from '@angular/material/icon';

@Component({
  standalone: true,
  imports: [...config.imports, MatIconModule],
  selector: config.selector,
  styles: [`:host { display: flex; width: 100%; }`],
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl,
})
export class GemBreadcrumbItem extends GemBreadcrumbItemComponent implements OnInit, OnDestroy {
  public isActive = false;

  private readonly router = inject(Router);
  private routerSubscription?: Subscription;

  ngOnInit(): void {
    this.updateActiveState();

    this.routerSubscription = this.router.events
      .pipe(
        filter(
          (event): event is NavigationEnd => event instanceof NavigationEnd,
        ),
      )
      .subscribe(() => this.updateActiveState());
  }

  ngOnDestroy(): void {
    this.routerSubscription?.unsubscribe();
  }

  public navigateOrAct(): void {
    if (this.routeUrl) {
      void this.router.navigateByUrl(this.routeUrl);
    }
  }

  private updateActiveState(): void {
    if (!this.routeUrl) {
      this.isActive = false;
      return;
    }

    this.isActive = this.router.isActive(this.routeUrl, {
      paths: 'exact',
      queryParams: 'ignored',
      fragment: 'ignored',
      matrixParams: 'ignored',
    });
  }
}
