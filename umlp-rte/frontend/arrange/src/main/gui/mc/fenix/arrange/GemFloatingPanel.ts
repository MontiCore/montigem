/* (c) https://github.com/MontiCore/monticore */

import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, HostBinding, HostListener, Input, ViewChild } from '@angular/core';
import {
  config,
  GemFloatingPanelComponent
} from '../../../../../../build/gui2java2ts/mc/fenix/arrange/GemFloatingPanelComponent';

/**
 * How far below the pressed place the upper edge of the floating panel opens, in pixels.
 */
const OFFSET = 8;

/**
 * How far the pointer may move between press and release, in pixels, for the two to still be a click.
 * Needed to exclude internal dragging or marking of text.
 */
const CLICK_TOLERANCE = 4;

@Component({
  standalone: true,
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [...config.imports],
  selector: config.selector,
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl
})
export class GemFloatingPanel extends GemFloatingPanelComponent {

  /**
   * All floating panels shown on the page, in the order they opened.
   * To close floating panels with ESC in the correct order they appeared
   */
  private static shown: GemFloatingPanel[] = [];

  /**
   * The press of the Escape key that has already closed a floating panel so we do not close all at the same time.
   */
  private static escapeUsed: Event | null = null;

  /**
   * The element around the wrapped GUI component. `left`, `top` and `pressed` are measured from its upper left corner.
   */
  @ViewChild('anchor') anchor?: ElementRef<HTMLElement>;

  /**
   * The element of the floating panel itself. Needed to tell a press inside the floating panel
   * from one outside, and to know the floating panel's size when it is kept inside.
   */
  @ViewChild('panel') panel?: ElementRef<HTMLElement>;

  /**
   * Where the floating panel is now, horizontally. Distance between the middle of the floating panels upper edge, in pixels from the left border of the
   * wrapped GUI component. Set from `pressed` when the floating panel opens, then updated by dragging.
   */
  left: number = 0;

  /**
   * Where the floating panel is now, vertically. Distance between the floating panels upper edge, in pixels from the upper border of the wrapped GUI component
   * Set from `pressed` when the floating panel opens updates when dragging.
   */
  top: number = 0;

  /**
   * Whether the shown floating panel is at its final place.
   * The floating panel stays invisible until it is moved inside the wrapped GUI component or the window, so it does not jump.
   */
  placed: boolean = false;

  /**
   * Where the pointer and the floating panel were when the drag began. Null while the floating panel is not dragged.
   */
  dragFrom: { x: number; y: number; left: number; top: number } | null = null;

  /**
   * Where the user pressed last, in pixels from the upper left corner of the wrapped GUI component. Needed because the page only
   * says that the floating panel shall open (`isOpen`), not where. It must not be equal to the current position of the floating panel.
   */
  private pressed: { x: number; y: number } = { x: 0, y: 0 };

  /**
   * Where the user pressed last, in pixels from the upper left corner of the browser window.
   * Needed to tell a drag from a click.
   */
  private pressedAt: { x: number; y: number } = { x: 0, y: 0 };

  /**
   * Whether the last press was inside the floating panel, e.g. on one of its buttons.
   * Such a click does not count as a click on the wrapped GUI component, so a button that closes the floating panel does not open it again.
   */
  private pressedInPanel: boolean = false;

  /**
   * Whether the last press on the wrapped GUI component has closed the floating panel (`closeOnComponentClick`).
   * The click of this press does not open the floating panel again.
   */
  private pressClosed: boolean = false;

  /**
   * Whether the last input was a mouse press on the wrapped GUI component.
   * A click made with the keyboard or a long press on a touch screen has no press.
   */
  private lastInputWasPress: boolean = false;

  /**
   * Watches the size of the wrapped GUI component to move a shown floating panel back inside.
   */
  private sizeObserver?: ResizeObserver;

  /** 
   * The listener for presses on the wrapped GUI component, kept so that it can be removed again. 
   */
  private readonly onPress = (event: MouseEvent): void => this.remember(event);

  /** 
   * The listener for clicks on the wrapped GUI component that had no press, kept so that it can be removed again. 
   */
  private readonly onClickWithoutPress = (event: MouseEvent): void => this.rememberWithoutPress(event);

  /**
   * The listener for a finger put on the wrapped GUI component, kept so that it can be removed again.
   * A long press on a touch screen is a right click without a mouse press.
   */
  private readonly onTouch = (): void => {
    this.lastInputWasPress = false;
  };

  /**
   * `host` is the element of the GemFloatingPanel in the page.
   * `changes` is needed to draw the floating panel at its new place when the size of the wrapped GUI component has changed.
   */
  constructor(private host: ElementRef<HTMLElement>, private changes: ChangeDetectorRef) {
    super();
  }

  override ngOnInit(): void {
    super.ngOnInit();
    // on the way down (`true`), before the wrapped GUI component itself sees the press: it may keep the event to
    // itself, e.g. a canvas. @HostListener can only listen on the way up.
    this.host.nativeElement.addEventListener('mousedown', this.onPress, true);
    this.host.nativeElement.addEventListener('click', this.onClickWithoutPress, true);
    this.host.nativeElement.addEventListener('contextmenu', this.onClickWithoutPress, true);
    this.host.nativeElement.addEventListener('touchstart', this.onTouch, { capture: true, passive: true });
    this.sizeObserver = new ResizeObserver(() => this.sizeChanged());
    this.sizeObserver.observe(this.host.nativeElement);
  }

  override ngOnDestroy(): void {
    this.host.nativeElement.removeEventListener('mousedown', this.onPress, true);
    this.host.nativeElement.removeEventListener('click', this.onClickWithoutPress, true);
    this.host.nativeElement.removeEventListener('contextmenu', this.onClickWithoutPress, true);
    this.host.nativeElement.removeEventListener('touchstart', this.onTouch, true);
    this.sizeObserver?.disconnect();
    GemFloatingPanel.shown = GemFloatingPanel.shown.filter(panel => panel !== this);
    super.ngOnDestroy();
  }

  /** The page's `width` and `height` as the size of this element: the wrapped GUI component inside can then fill it, e.g. with 100%. */
  @HostBinding('style.width')
  get hostWidth(): string {
    return this.width;
  }

  @HostBinding('style.height')
  get hostHeight(): string {
    return this.height;
  }

  public override get isOpen(): boolean {
    return this._isOpen;
  }

  /**
   * The page has changed `isOpen`.
   *
   * true -> Opens when `page` is set in `openOn`. The floating panel opens at the place pressed last.
   * false -> closing the floating panel
   */
  @Input()
  public override set isOpen(isOpen: boolean) {
    if (!isOpen) {
      this.close();
    } else if (this.opensOn('page')) {
      this.open('page');
    }
  }

  /**
   * Shows the floating panel centred below the place pressed last.
   * Writes `isOpen` back to the page 
   * Callback `opened` with the way of `openOn` that has opened it.
   */
  private open(way: string): void {
    if (this.isOpen) {
      // an open floating panel is only moved by the user, by dragging; to show it at another place it is closed first
      return;
    }
    this.left = this.pressed.x;
    this.top = this.pressed.y + OFFSET;
    this.placed = false;
    GemFloatingPanel.shown.push(this);
    this._isOpen = true;
    this.isOpenChange.emit(true);
    this.opened.emit(way);
    // once the floating panel is drawn its size is known: keep it inside the wrapped GUI component or the window, then show it
    setTimeout(() => {
      this.keepInside ? this.keepInComponent() : this.keepInWindow();
      this.placed = true;
    });
  }

  /**
   * Hides the floating panel. Writes `isOpen` back to the page 
   * Callback `closed` informs that the panel was closed
   */
  close(): void {
    if (!this.isOpen) {
      return;
    }
    GemFloatingPanel.shown = GemFloatingPanel.shown.filter(panel => panel !== this);
    this._isOpen = false;
    this.isOpenChange.emit(false);
    this.closed.emit();
  }

  /** 
   * Whether `openOn` contains this way of opening. 
   * Without `openOn` nothing opens the floating panel. 
   */
  private opensOn(way: string): boolean {
    return !!this.openOn && this.openOn.includes(way);
  }

  /** 
   * Remembers where the wrapped GUI component was pressed and whether this press closes the floating panel
   *  a press inside the floating panel does not count. 
   */
  private remember(event: MouseEvent): void {
    this.lastInputWasPress = true;
    this.pressedAt = { x: event.clientX, y: event.clientY };
    this.pressedInPanel = !!this.panel?.nativeElement.contains(event.target as Node);
    // seen before `outsideClicked` closes the floating panel: this listener is on the way down
    this.pressClosed = this.isOpen && !this.pressedInPanel && this.closeOnComponentClick;
    if (!this.anchor || this.pressedInPanel) {
      return;
    }
    const box = this.anchor.nativeElement.getBoundingClientRect();
    this.pressed = { x: event.clientX - box.left, y: event.clientY - box.top };
  }

  /**
   * A click on the wrapped GUI component that had no mouse press, e.g. Enter on one of its buttons or a long press on a touch screen.
   *
   * Remembers the place: the finger, or else below the element that was clicked.
   * Closes the floating panel if `closeOnComponentClick` is set.
   */
  private rememberWithoutPress(event: MouseEvent): void {
    // a click made by a key or by code counts no presses (`detail`)
    if (this.lastInputWasPress && !(event.type === 'click' && event.detail === 0)) {
      return;
    }
    const target = event.target as HTMLElement;
    this.pressedInPanel = !!this.panel?.nativeElement.contains(target);
    this.pressClosed = this.isOpen && !this.pressedInPanel && this.closeOnComponentClick;
    if (this.anchor && !this.pressedInPanel) {
      const box = this.anchor.nativeElement.getBoundingClientRect();
      const clicked = target.getBoundingClientRect();
      // a long press says where the finger is; a click made with a key has no place of its own
      const atPointer = event.type === 'contextmenu' && (event.clientX !== 0 || event.clientY !== 0);
      this.pressed = atPointer
        ? { x: event.clientX - box.left, y: event.clientY - box.top }
        : { x: clicked.left + clicked.width / 2 - box.left, y: clicked.bottom - box.top };
    }
    if (this.pressClosed) {
      this.close();
    }
  }

  /** A key was pressed: a click that follows was not made with the mouse. */
  @HostListener('document:keydown')
  keyPressed(): void {
    this.lastInputWasPress = false;
  }

  /**
   * A click on the wrapped GUI component
   * `way` distingishes `"leftClick"` and `"rightClick"`.
   *
   * If the `way` is included in `openOn` it opens the floating panel at the pointer, unless
   * the press of this click has just closed the floating panel.
   *
   * A drag is not a click: after marking text or moving something in the wrapped GUI component the floating panel stays closed.
   */
  componentClicked(way: string, event: MouseEvent): void {
    if (this.opensOn(way) && !this.pressClosed && !this.pressedInPanel && !this.dragged(event)) {
      this.open(way);
    }
  }

  /**
   * A right click on the wrapped GUI component. Only report  if `opensOn` includes `rightClick`
   */
  componentRightClicked(event: MouseEvent): void {
    if (!this.opensOn('rightClick') || this.pressedInPanel) {
      return;
    }
    event.preventDefault();
    this.componentClicked('rightClick', event);
  }

  /** 
   * Whether the pointer has moved between the press and this click of the mouse.
   * If the distance between mouse down and mouse up is > CLICK_TOLERANCE then we ignore it
   */
  private dragged(event: MouseEvent): boolean {
    if (!this.lastInputWasPress) {
      return false;
    }
    return Math.hypot(event.clientX - this.pressedAt.x, event.clientY - this.pressedAt.y) > CLICK_TOLERANCE;
  }

  /** 
   * A click inside the floating panel does not reach the wrapped GUI component below it. 
   */
  contentClicked(event: MouseEvent): void {
    event.stopPropagation();
  }

  /**
   * A press anywhere on the page while the floating panel is shown.
   * Closes the floating panel if the press is outside of it and `closeOnComponentClick` or `closeOnOutsideClick` is set for this place.
   */
  @HostListener('document:mousedown', ['$event'])
  outsideClicked(event: MouseEvent): void {
    const target = event.target as Node;
    if (!this.isOpen || this.panel?.nativeElement.contains(target)) {
      // a press inside the floating panel never closes it
      return;
    }
    const onComponent = this.host.nativeElement.contains(target);
    if (onComponent ? this.closeOnComponentClick : this.closeOnOutsideClick) {
      this.close();
    }
  }

  /** 
   * The Escape key closes the floating panel that was opened last.
   * One floating panel for each press of the key. 
   */
  @HostListener('document:keydown.escape', ['$event'])
  escapePressed(event: Event): void {
    const shown = GemFloatingPanel.shown;
    if (GemFloatingPanel.escapeUsed === event || shown[shown.length - 1] !== this) {
      return;
    }
    GemFloatingPanel.escapeUsed = event;
    this.close();
  }

  /**
   * A press on the header of the floating panel begins a drag. The header is the only handle.
   */
  dragStarted(event: MouseEvent): void {
    if (!this.draggable || event.button !== 0) {
      return;
    }
    this.dragFrom = { x: event.clientX, y: event.clientY, left: this.left, top: this.top };
    // no text is marked while dragging
    event.preventDefault();
  }

  /** 
   * TOUCH
   * 
   * A finger on the header of the floating panel begins a drag, as a press of the mouse does. 
   */
  dragStartedByTouch(event: TouchEvent): void {
    const finger = event.touches[0];
    if (!this.draggable || !finger) {
      return;
    }
    this.dragFrom = { x: finger.clientX, y: finger.clientY, left: this.left, top: this.top };
    // the browser does not make a mouse press out of this touch
    event.preventDefault();
  }

  /** 
   * While dragging: moves the floating panel as far as the pointer has moved. 
   * Listens on the page, as the pointer may leave the floating panel. 
   */
  @HostListener('document:mousemove', ['$event'])
  dragMoved(event: MouseEvent): void {
    this.dragTo(event.clientX, event.clientY);
  }

  /** 
   * While dragging with a finger: as `dragMoved`. 
   */
  @HostListener('document:touchmove', ['$event'])
  dragMovedByTouch(event: TouchEvent): void {
    const finger = event.touches[0];
    if (finger) {
      this.dragTo(finger.clientX, finger.clientY);
    }
  }

  /** 
   * Moves the dragged floating panel as far as the pointer or finger has moved since the drag began. 
   */
  private dragTo(x: number, y: number): void {
    if (this.dragFrom === null) {
      return;
    }
    this.left = this.dragFrom.left + x - this.dragFrom.x;
    this.top = this.dragFrom.top + y - this.dragFrom.y;
    this.keepInComponent();
  }

  /** 
   * The mouse button was released or the finger lifted anywhere
   * The drag is over. 
   */
  @HostListener('document:mouseup')
  @HostListener('document:touchend')
  @HostListener('document:touchcancel')
  dragEnded(): void {
    this.dragFrom = null;
  }

  /**
   * The wrapped GUI component or the browser window has another size.
   * A shown floating panel is moved back inside the wrapped GUI component (`keepInside`) or the window.
   */
  @HostListener('window:resize')
  sizeChanged(): void {
    if (!this.isOpen || !this.placed) {
      return;
    }
    this.keepInside ? this.keepInComponent() : this.keepInWindow();
    this.changes.detectChanges();
  }

  /** 
   * Moves the floating panel back into the wrapped GUI component, if the page wants that. 
   */
  private keepInComponent(): void {
    const panel = this.panel?.nativeElement;
    const anchor = this.anchor?.nativeElement;
    if (!this.keepInside || !panel || !anchor) {
      return;
    }
    // left is the middle of the floating panel; a floating panel larger than the wrapped GUI component starts at its upper left corner
    const half = panel.offsetWidth / 2;
    this.left = Math.max(half, Math.min(anchor.clientWidth - half, this.left));
    this.top = Math.max(0, Math.min(anchor.clientHeight - panel.offsetHeight, this.top));
  }

  /** 
   * Moves a floating panel that may leave the wrapped GUI component (`keepInside = false`) back into the browser window.
   * Choose tolerance of 4 pixels inwards of the wrapped component
   */
  private keepInWindow(): void {
    const panel = this.panel?.nativeElement;
    if (!panel) {
      return;
    }
    const box = panel.getBoundingClientRect();
    const tooFarRight = box.right - (window.innerWidth - 4);
    const tooFarDown = box.bottom - (window.innerHeight - 4);
    if (box.left < 4) {
      this.left += 4 - box.left;
    }
    if (tooFarRight > 0) {
      this.left -= tooFarRight;
    }
    if (tooFarDown > 0) {
      this.top -= tooFarDown;
    }
  }
}
