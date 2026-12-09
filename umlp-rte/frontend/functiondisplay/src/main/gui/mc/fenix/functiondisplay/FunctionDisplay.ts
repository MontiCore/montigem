/* (c) https://github.com/MontiCore/monticore */

import {Component, ElementRef, Input, ViewChild, AfterViewInit} from "@angular/core";
import { CommonModule } from '@angular/common';
import { GemListUtil } from '@umlp/commonj2ts';
import { config, FunctionDisplayComponent } from '../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/FunctionDisplayComponent';
import ELK from 'elkjs/lib/elk.bundled';
import { Function4Display } from "../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/functionstructure4fenix/Function4Display";
import { Function4DisplayBuilder } from "../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/functionstructure4fenix/Function4DisplayBuilder";
import { Port4Display } from "../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/functionstructure4fenix/Port4Display";
import { Channel4Display } from "../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/functionstructure4fenix/Channel4Display";
import { Port4Elk, Funktion4Elk } from "./FunctionStructure4Fenix";
import { FunctionAction } from "../../../../../../build/gui2java2ts/mc/fenix/functiondisplay/functionstructure4fenix/FunctionAction";

/** Names of the association lists of the <<pojoCD>> classes that are cached (see `listCache`). */
type CachedListName = 'In' | 'Out' | 'SubFunction' | 'StateLabels' | 'Port4Display';

/** One rendered label of a channel edge (a forked channel has one label per edge). */
interface ChannelLabelSvg {
  bg: SVGRectElement;
  text: SVGTextElement;
  midX: number;
  midY: number;
  offsetX: number;
  offsetY: number;
  fontSize: number;
}

/** SVG elements rendered for one logical channel. */
interface ChannelSvgEntry {
  elements: Set<Element>;
  groups: Set<Element>;
  channel: Channel4Display;
  labels: ChannelLabelSvg[];
}

/**
 * Component for displaying and interacting with C&C (Component & Connector) models.
 * Supports ELK-based layouting, zooming, panning, and a minimap.
 */
@Component({
  standalone: true,
  imports: [...config.imports, CommonModule],
  selector: config.selector,
  styleUrls: config.styleUrls,
  templateUrl: config.templateUrl,
})
export class FunctionDisplay extends FunctionDisplayComponent implements AfterViewInit {
  /** The currently displayed function data. */
  public _data: Function4Display;

  /** ELK layout engine instance. */
  private elk = new ELK();
  /** The internal representation of the function tree for ELK. */
  private elkdata: Funktion4Elk;

  /** Maps port connection strings to their logical channels. */
  private connectionMap = new Map<string, Channel4Display>();
  /** Maps generated IDs to channel objects. */
  private channelIdMap = new Map<string, Channel4Display>();
  /** Maps CD ports to one or more ELK port representations. */
  private portElkMap = new Map<Port4Display, Port4Elk[]>();
  /** Maps stable function keys to their rendered SVG element and model object. */
  private functionSvgMap = new Map<string, {element: Element, f: Function4Display}>();
  /** Maps logical channel IDs to their SVG element sets and the original channel. */
  private channelSvgMap = new Map<string, ChannelSvgEntry>();
  /** Maps stable function keys to their state labels SVG group and text elements. */
  private functionStateLabelsMap = new Map<string, { group: Element, node: any, texts: Element[], key?: string }>();
  /** Topology signature of the currently layouted SVG diagram to detect value-only updates. */
  private lastTopologySignature: string = '';
  /** Maps stable port keys to their rendered SVG element and model object. */
  /**
   * Rendered port boxes by "<owner function>.<port>". The owner is taken from the node the port is
   * drawn on, because Port4Display objects usually carry no owner (all keys would be "?.<port>" and
   * equally named ports of different functions, e.g. both targets of a forked channel, would
   * overwrite each other so only one of them could be highlighted).
   */
  private portSvgMap = new Map<string, {element: Element, p: Port4Display}[]>();

  /** Current pan/zoom state. */
  private isPanning = false;
  private startPanClient = { x: 0, y: 0 };
  private startViewBox = { x: 0, y: 0 };
  private currentViewBox = { x: 0, y: 0, w: 0, h: 0 };
  private originalViewBox = { x: 0, y: 0, w: 0, h: 0 };
  private hasDragged = false;
  private panListenersAttached = false;

  /** Pending selection values that may arrive before the SVG is rendered. */
  private pendingSelectedFunctions: Function4Display[] | null = null;
  private pendingSelectedChannels: Channel4Display[] | null = null;
  private pendingSelectedPorts: Port4Display[] | null = null;
  private renderGeneration = 0;
  /** Generation of incoming data; only the newest data may be applied after its lists are loaded. */
  private dataGeneration = 0;
  /** Newest data that has not been processed yet, and the timer that processes it. */
  private pendingData: any = null;
  private pendingDataTimer: any = null;
  private lastDataProcessedMs = 0;
  /**
   * Live data can replace the input many times per second (every new stream value produces a
   * new display object). Values are applied at most this often; the newest data always wins.
   */
  private static readonly MIN_UPDATE_INTERVAL_MS = 250;
  /** Topology signature of the layout that is currently computed by ELK, null if none. */
  private layoutInFlightSignature: string | null = null;
  /** Newest data that arrived for the in-flight layout; applied in place once it is rendered. */
  private dataForInFlightLayout: Function4Display | null = null;

  /** Context menu visibility and position. */
  public contextMenuVisible = false;
  public contextMenuX = 0;
  public contextMenuY = 0;
  /** The function on which the context menu was opened. */
  private contextMenuTargetFunction: Function4Display | null = null;

  @ViewChild('container', { static: false }) container!: ElementRef;

  /** Internal ID for the root wrapper node. */
  private static wrapperId = '----------------'

  constructor() {
    super();
  }

  ngAfterViewInit(): void {
    if (this._data) {
      this.layoutAndRender(this._data);
    }
  }

  /** Cache for logical channel identification. */
  private channelIdentityMap: Channel4Display[] = [];

  /**
   * Caches the resolved plain-array contents of the association lists of the
   * <<pojoCD>> classes (Port4Display[], Function4Display[], String[]). Their
   * getters (e.g. `getInList()`) are async and return a fresh AsyncList on
   * every call, so the cache is keyed by the owning object and the list name.
   * Every list reachable from the currently displayed function tree is
   * resolved once asynchronously via `preloadLists` before any synchronous
   * ELK/SVG processing starts. `getCachedList` is then a safe synchronous lookup.
   */
  private listCache = new Map<any, Map<CachedListName, any[]>>();

  private async resolveList<T>(owner: any, name: CachedListName): Promise<T[]> {
    if (owner == null) return [];
    const cached = this.listCache.get(owner)?.get(name);
    if (cached) return cached as T[];
    const list = await owner["get" + name + "List"]();
    const arr: T[] = list == null ? [] : Array.isArray(list) ? list : await GemListUtil.toArraySync(list);
    this.setCachedList(owner, name, arr);
    return arr;
  }

  private setCachedList(owner: any, name: CachedListName, arr: any[]): void {
    let entry = this.listCache.get(owner);
    if (!entry) {
      entry = new Map<CachedListName, any[]>();
      this.listCache.set(owner, entry);
    }
    entry.set(name, arr);
  }

  private getCachedList<T>(owner: any, name: CachedListName): T[] {
    if (owner == null) return [];
    const cached = this.listCache.get(owner)?.get(name);
    if (cached) return cached as T[];
    // Not preloaded: only a getter that already returns a plain array can be read synchronously.
    const getter = owner["get" + name + "List"];
    const list = typeof getter === "function" ? getter.call(owner) : null;
    return Array.isArray(list) ? list : [];
  }

  /**
   * Recursively resolves every Port4Display[]/Function4Display[]/String[] list
   * reachable from the given function (including channel port lists) into
   * `listCache`, so that the rest of the (synchronous) layout/render pipeline
   * can read them via `getCachedList`.
   */
  private async preloadLists(funk: Function4Display): Promise<void> {
    if (!funk) return;
    const inList = await this.resolveList<Port4Display>(funk, 'In');
    const outList = await this.resolveList<Port4Display>(funk, 'Out');
    const subList = await this.resolveList<Function4Display>(funk, 'SubFunction');
    await this.resolveList<string>(funk, 'StateLabels');

    for (const port of [...inList, ...outList]) {
      const channel = port.getChannel4Display();
      if (channel) {
        await this.resolveList<Port4Display>(channel, 'Port4Display');
      }
    }
    for (const sub of subList) {
      await this.preloadLists(sub);
    }
  }

  /**
   * Generates a stable logical ID for a channel based on its ports.
   * Ports are identified by owner function name + port name so that IDs stay
   * stable even when the parent component creates fresh Channel4Display objects.
   */
  private getLogicalChannelId(channel: Channel4Display): string {
    if (!channel) return "";
    const key = this.getChannelPortKey(channel);

    for (let i = 0; i < this.channelIdentityMap.length; i++) {
       if (this.getChannelPortKey(this.channelIdentityMap[i]) === key) {
         return "ch_" + i;
       }
    }

    this.channelIdentityMap.push(channel);
    return "ch_" + (this.channelIdentityMap.length - 1);
  }

  private getChannelPortKey(channel: Channel4Display): string {
    const ports: Port4Display[] = this.getCachedList<Port4Display>(channel, 'Port4Display');
    return ports.map(p => this.getPortKey(p)).sort().join('|');
  }

  private getPortKey(port: Port4Display): string {
    const owner = port.getOwnerIn() || port.getOwnerOut();
    const ownerName = owner ? owner.getName() : '?';
    return ownerName + '.' + port.getName();
  }

  /**
   * Main entry point for the component. When data is set:
   * - If the topology (nodes, ports, connections) is identical to what is rendered,
   *   we update state and channel labels in-place without touching the SVG DOM tree,
   *   preventing any screen flicker or layout recalculation.
   * - If the topology changed (e.g. initial render or navigating to a new asset),
   *   the full ELK layout and SVG render pipeline is executed.
   */
  public override setData(data: any): void {
    if (data == null) return;
    if (this._data === data) return;
    super.setData(data);
    this._data = data;
    this.pendingData = data;
    if (this.pendingDataTimer != null) return;
    const wait = Math.max(0, this.lastDataProcessedMs + FunctionDisplay.MIN_UPDATE_INTERVAL_MS - Date.now());
    this.pendingDataTimer = setTimeout(() => {
      this.pendingDataTimer = null;
      this.lastDataProcessedMs = Date.now();
      const latest = this.pendingData;
      this.pendingData = null;
      if (latest) this.processData(latest);
    }, wait);
  }

  private processData(data: any): void {
    const generation = ++this.dataGeneration;

    this.preloadLists(data).then(() => {
      if (generation !== this.dataGeneration) return;
      const newSignature = this.getTopologySignature(data);
      // A value update must not abort a running layout of the same topology (e.g. after a filter
      // change while live values keep arriving): the layout would never be rendered and the old
      // SVG would keep receiving in-place updates. The newest values are applied once it is done.
      if (this.layoutInFlightSignature === newSignature) {
        this.dataForInFlightLayout = data;
        return;
      }
      const containerElement = this.container?.nativeElement;
      const hasExistingSvg = containerElement && containerElement.firstChild != null;
      if (hasExistingSvg && this.layoutInFlightSignature == null && this.lastTopologySignature === newSignature) {
        this.updateValuesInPlace(data);
      } else {
        this.lastTopologySignature = newSignature;
        this.layoutInFlightSignature = newSignature;
        this.dataForInFlightLayout = null;
        this.layoutAndRender(data, true);
      }
    }).catch(e => {
      if (generation !== this.dataGeneration) return;
      console.error("Error preloading function display data in setData:", e);
      this.layoutInFlightSignature = null;
      this.layoutAndRender(data);
    });
  }

  @Input()
  public override set data(data: Function4Display) {
    this.setData(data);
  }

  /**
   * Computes a structural signature of the function hierarchy (names, ports, subfunctions)
   * to detect whether incoming data represents a topology change or just live telemetry value updates.
   */
  private getTopologySignature(funk: Function4Display): string {
    if (!funk) return '';
    let sig = funk.getName() || '';
    const inList = this.getCachedList<Port4Display>(funk, 'In');
    // visibility and line style of the connected channel belong to the topology: hiding a
    // channel (e.g. a flow type filter) needs a new layout, not an in-place value update
    const channelSig = (p: Port4Display) => {
      const c = p.getChannel4Display();
      return c ? `:${c.isVisible()}:${c.getLineStyle()}` : '';
    };
    for (const p of inList) {
      sig += `|in:${p.getName()}${channelSig(p)}`;
    }
    const outList = this.getCachedList<Port4Display>(funk, 'Out');
    for (const p of outList) {
      sig += `|out:${p.getName()}${channelSig(p)}`;
    }
    sig += `|states:${this.getCachedList<string>(funk, 'StateLabels').length}`;
    const subList = this.getCachedList<Function4Display>(funk, 'SubFunction');
    for (const s of subList) {
      sig += `|sub:[${this.getTopologySignature(s)}]`;
    }
    return sig;
  }

  /**
   * Performs an instant, flicker-free update of state labels and channel edge labels in the DOM.
   */
  private updateValuesInPlace(data: Function4Display): void {
    const updateFunctionRecursive = (funk: Function4Display) => {
      if (!funk) return;
      const key = this.getFunctionKey(funk);
      const stateEntry = this.functionStateLabelsMap.get(key);
      const stateLabels: string[] = this.getCachedList<string>(funk, 'StateLabels');
      // unchanged labels are not redrawn (most updates change only a few values)
      const stateKey = stateLabels.join('|');
      if (stateEntry && stateEntry.group && stateEntry.key !== stateKey) {
        stateEntry.key = stateKey;
        stateEntry.group.innerHTML = '';
        stateEntry.texts = [];
        stateEntry.texts.push(...this.drawStateLabels(stateEntry.group, stateEntry.node, stateLabels));
      }

      // Update channel labels connected to ports
      const inList = this.getCachedList<Port4Display>(funk, 'In');
      const outList = this.getCachedList<Port4Display>(funk, 'Out');
      for (const p of [...inList, ...outList]) {
        const channel = p.getChannel4Display();
        if (channel) {
          const channelId = this.getLogicalChannelId(channel);
          const chEntry = this.channelSvgMap.get(channelId);
          // A channel with more than two ports (fork) is drawn as several edges, each with its
          // own label, so every label of the channel has to be updated.
          if (chEntry) {
            const newLabel = channel.getChannelLabel() ?? '';
            for (const label of chEntry.labels) {
              if (label.text.textContent === newLabel) continue;
              label.text.textContent = newLabel;
              if (newLabel.trim().length > 0) {
                const bgW = newLabel.length * 6 + 8;
                const bgH = label.fontSize + 4;
                label.bg.setAttribute("x", `${label.midX - bgW / 2 + label.offsetX}`);
                label.bg.setAttribute("y", `${label.midY - bgH / 2 + label.offsetY}`);
                label.bg.setAttribute("width", `${bgW}`);
                label.bg.setAttribute("height", `${bgH}`);
                label.bg.style.display = 'block';
                label.text.style.display = 'block';
              } else {
                label.bg.style.display = 'none';
                label.text.style.display = 'none';
              }
            }
          }
        }
      }

      const subList = this.getCachedList<Function4Display>(funk, 'SubFunction');
      for (const sub of subList) {
        updateFunctionRecursive(sub);
      }
    };

    updateFunctionRecursive(data);
  }

  private layoutAndRender(data: Function4Display, listsPreloaded = false): void {
    if (!data) return;
    const generation = ++this.renderGeneration;

    // Reset internal state for the new model
    this.channelIdentityMap = [];
    if (!listsPreloaded) {
      this.listCache = new Map<any, Map<CachedListName, any[]>>();
    }
    this.connectionMap = new Map<string, Channel4Display>();
    this.channelIdMap = new Map<string, Channel4Display>();
    this.portElkMap = new Map<Port4Display, Port4Elk[]>();
    this.functionSvgMap = new Map<string, {element: Element, f: Function4Display}>();
    this.channelSvgMap = new Map<string, ChannelSvgEntry>();
    this.functionStateLabelsMap = new Map<string, { group: Element, node: any, texts: Element[], key?: string }>();
    this.portSvgMap = new Map<string, {element: Element, p: Port4Display}[]>();

    const wrapped = this.addWrapper(data);
    const preload = listsPreloaded ? Promise.resolve() : this.preloadLists(wrapped);
    preload.then(() => {
      if (generation === this.renderGeneration) {
        this.renderLayouted(wrapped, generation);
      }
    }).catch(e => console.error("Error preloading function display lists:", e));
  }

  private renderLayouted(wrapped: Function4Display, generation: number): void {
    // 1. Transform CD model to ELK format (wrapped in a root node)
    this.elkdata = this.funk2elkfunk(wrapped, this.maxDepthFor(wrapped));
    let transformed = this.transform(this.elkdata);

    // 2. Perform ELK layouting
    let layouted = this.elk.layout(transformed, {
      layoutOptions: {
        'elk.port.borderOffset': "-10",
        'elk.nodeLabels.placement': "[H_CENTER, V_CENTER, INSIDE]",
        "elk.layered.spacing.baseValue": "40",
        "elk.spacing.portPort": "10",
        "elk.spacing.portsSurrounding": "[top=10,left=10,bottom=10,right=10]",
        "elk.nodeLabels.padding": "[top=30,left=10,bottom=10,right=10]",
        "elk.layered.considerModelOrder.portModelOrder": "true",
        "elk.portLabels.placement": "INSIDE",
        "elk.portAlignment.west": "BEGIN",
        "elk.portAlignment.east": "END",
        "elk.alignment": "AUTOMATIC",
        "elk.padding": "[top=30,left=30,bottom=30,right=30]",
        "elk.layered.nodePlacement.strategy": "SIMPLE",
      }
    });

    // 3. Render the resulting layout as SVG
    layouted.then(v => {
      if (generation !== this.renderGeneration) return;
      if (!this.container || !this.container.nativeElement) {
        // not attached yet: ngAfterViewInit renders again, updates must not wait for this layout
        this.finishLayout();
        return;
      }
      const containerElement = this.container.nativeElement;

      if (containerElement.firstChild) {
        containerElement.innerHTML = '';
      }

      containerElement.appendChild(this.renderNode(v));

      // Setup viewbox for pan/zoom
      this.currentViewBox = { x: 0, y: 0, w: v.width, h: v.height };
      this.originalViewBox = { x: 0, y: 0, w: v.width, h: v.height };
      containerElement.setAttribute("viewBox", `${this.currentViewBox.x} ${this.currentViewBox.y} ${this.currentViewBox.w} ${this.currentViewBox.h}`);
      // top-aligned: a wide diagram in a taller container otherwise sits in the middle of an empty
      // band; the aspect ratio lets a host size the container to the diagram (height: auto)
      containerElement.setAttribute('preserveAspectRatio', 'xMidYMin meet');
      containerElement.style.aspectRatio = `${v.width} / ${v.height}`;

      // Styling the container
      containerElement.style.width = `100%`;
      containerElement.style.height = `100%`;
      containerElement.style.minHeight = `180px`;
      containerElement.style.border = `1px solid var(--color-border, #ccc)`;
      containerElement.style.borderRadius = `4px`;
      containerElement.style.backgroundColor = FunctionDisplay.canvasColor;
      // SVG text inherits fill; without it, unstyled texts (port labels) stay black in dark mode
      containerElement.style.fill = FunctionDisplay.textColor;
      containerElement.style.cursor = `default`;

      this.attachPanListeners();
      this.addOutsideClickListener();

      // Apply any selection that arrived before the SVG was ready
      this.applySelectedFunctions();
      this.applySelectedChannels();
      this.applySelectedPorts();
      setTimeout(() => {
        this.applySelectedFunctions();
        this.applySelectedChannels();
        this.applySelectedPorts();
      }, 0);

      // Handle Minimap rendering if requested
      const parent = containerElement.parentElement;
      if (parent) {
        if (getComputedStyle(parent).position === 'static') {
          parent.style.position = 'relative';
        }

        const oldMinimap = parent.querySelector('.function-minimap-container');
        if (oldMinimap) {
          parent.removeChild(oldMinimap);
        }

        if (this.isShowMinimap() !== false) {
          this.initMinimap(containerElement, parent);
        }
      }

      this.finishLayout();
    }).catch(e => {
      console.error("Error in ELK layout/render:", e);
      this.finishLayout();
    });
  }

  /** Ends the in-flight layout and applies values that arrived while it was computed. */
  private finishLayout(): void {
    this.layoutInFlightSignature = null;
    const latest = this.dataForInFlightLayout;
    this.dataForInFlightLayout = null;
    if (latest) {
      this.updateValuesInPlace(latest);
    }
  }

  /**
   * Initializes and renders the minimap overlay.
   */
  private initMinimap(containerElement: SVGSVGElement, parent: HTMLElement) {
    const minimapContainer = document.createElement('div');
    minimapContainer.className = 'function-minimap-container';
    minimapContainer.style.position = 'absolute';
    minimapContainer.style.bottom = '20px';
    minimapContainer.style.left = '20px';
    minimapContainer.style.width = '150px';
    minimapContainer.style.height = '100px';
    minimapContainer.style.backgroundColor = FunctionDisplay.canvasColor;
    minimapContainer.style.border = '1px solid #aaa';
    minimapContainer.style.borderRadius = '4px';
    minimapContainer.style.boxShadow = '0 2px 4px rgba(0,0,0,0.1)';
    minimapContainer.style.zIndex = '9';
    minimapContainer.style.overflow = 'hidden';
    minimapContainer.style.cursor = 'pointer';

    const svgNS = "http://www.w3.org/2000/svg";
    const minimapSvg = document.createElementNS(svgNS, 'svg') as unknown as SVGSVGElement;
    minimapSvg.style.width = '100%';
    minimapSvg.style.height = '100%';
    minimapSvg.style.display = 'block';
    minimapSvg.setAttribute("viewBox", `${this.originalViewBox.x} ${this.originalViewBox.y} ${this.originalViewBox.w} ${this.originalViewBox.h}`);
    minimapSvg.setAttribute("preserveAspectRatio", "xMidYMid meet");

    // Copy the main SVG content to the minimap
    minimapSvg.innerHTML = containerElement.innerHTML;

    const indicator = document.createElement('div');
    indicator.style.position = 'absolute';
    indicator.style.border = '2px solid rgba(0, 120, 215, 0.8)';
    indicator.style.backgroundColor = 'rgba(0, 120, 215, 0.2)';
    indicator.style.boxSizing = 'border-box';
    indicator.style.pointerEvents = 'none';
    indicator.style.transition = 'all 0.1s ease-out';

    minimapContainer.appendChild(minimapSvg);
    minimapContainer.appendChild(indicator);
    parent.appendChild(minimapContainer);

    /**
     * Updates the minimap highlight rectangle based on the current viewbox.
     * Complex math is needed to account for preserveAspectRatio scaling (letterboxing/pillarboxing).
     */
    const updateMinimapIndicator = () => {
      const mapW = 150;
      const mapH = 100;
      const rect = containerElement.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) return;

      const viewRatio = this.currentViewBox.w / this.currentViewBox.h;
      const containerRatio = rect.width / rect.height;
      let visibleW = this.currentViewBox.w;
      let visibleH = this.currentViewBox.h;

      // Account for pillarboxing or letterboxing
      if (containerRatio > viewRatio) {
          visibleW = this.currentViewBox.h * containerRatio;
      } else {
          visibleH = this.currentViewBox.w / containerRatio;
      }

      const origW = this.originalViewBox.w;
      const origH = this.originalViewBox.h;
      if (origW === 0 || origH === 0) return;

      const mapRatio = mapW / mapH;
      const origRatio = origW / origH;
      let minimapScale;
      let xOffset = 0;
      let yOffset = 0;

      if (mapRatio > origRatio) {
          minimapScale = mapH / origH;
          xOffset = (mapW - (origW * minimapScale)) / 2;
      } else {
          minimapScale = mapW / origW;
          yOffset = (mapH - (origH * minimapScale)) / 2;
      }

      const visibleX = this.currentViewBox.x - (visibleW - this.currentViewBox.w) / 2;
      const visibleY = this.currentViewBox.y - (visibleH - this.currentViewBox.h) / 2;
      const indX = xOffset + ((visibleX - this.originalViewBox.x) * minimapScale);
      const indY = yOffset + ((visibleY - this.originalViewBox.y) * minimapScale);
      const indW = visibleW * minimapScale;
      const indH = visibleH * minimapScale;

      indicator.style.left = `${indX}px`;
      indicator.style.top = `${indY}px`;
      indicator.style.width = `${indW}px`;
      indicator.style.height = `${indH}px`;
    };

    updateMinimapIndicator();

    // Minimap interaction: jump to clicked area
    minimapContainer.addEventListener('mousedown', (e: MouseEvent) => {
        e.preventDefault();
        const rect = minimapContainer.getBoundingClientRect();
        const clickX = e.clientX - rect.left;
        const clickY = e.clientY - rect.top;
        const mapW = 150;
        const mapH = 100;
        const origW = this.originalViewBox.w;
        const origH = this.originalViewBox.h;
        const effectiveScale = Math.min(mapW / origW, mapH / origH);
        const xOffset = (mapW - (origW * effectiveScale)) / 2;
        const yOffset = (mapH - (origH * effectiveScale)) / 2;
        const targetSvgX = this.originalViewBox.x + ((clickX - xOffset) / effectiveScale);
        const targetSvgY = this.originalViewBox.y + ((clickY - yOffset) / effectiveScale);
        this.currentViewBox.x = targetSvgX - (this.currentViewBox.w / 2);
        this.currentViewBox.y = targetSvgY - (this.currentViewBox.h / 2);
        this.constrainViewBox();
        containerElement.setAttribute('viewBox', `${this.currentViewBox.x} ${this.currentViewBox.y} ${this.currentViewBox.w} ${this.currentViewBox.h}`);
        updateMinimapIndicator();
    });

    // Hook into attribute changes to keep the minimap synced
    const originalSetAttribute = containerElement.setAttribute.bind(containerElement);
    containerElement.setAttribute = function(name: string, value: string) {
        originalSetAttribute(name, value);
        if (name === 'viewBox') {
            updateMinimapIndicator();
        }
    };
  }


  /**
   * Stores the selected function list and applies highlighting if the SVG already exists.
   * Overriding the generated TOP setter is necessary because the generated component
   * calls this setter instead of the Angular input setter below.
   */
  public override setSelectedFunctions(f: Function4Display[]){
    this.pendingSelectedFunctions = f;
    super.setSelectedFunctions(f);
    this.applySelectedFunctions();
    setTimeout(() => this.applySelectedFunctions(), 0);
  }

  private applySelectedFunctions() {
    const f = this.pendingSelectedFunctions;
    if (f == null || this.functionSvgMap.size === 0){
      return;
    }
    const selectedKeys = new Set<string>(f.map(fi => this.getFunctionKey(fi).toLowerCase()));
    this.functionSvgMap.forEach((value, key) => {
      if (selectedKeys.has(key.toLowerCase())){
        this.markElement(value.element, value.f.getBorderColorHover());
      } else {
        this.unmarkElement(value.element, value.f.getBorderColor());
      }
    })
  }

  private getFunctionKey(f: Function4Display): string {
    return f && f.getName() ? f.getName().trim() : '';
  }

  private isFunctionSelected(f: Function4Display): boolean {
    const key = this.getFunctionKey(f).toLowerCase();
    const selected = this.pendingSelectedFunctions || [];
    return selected.some(sf => this.getFunctionKey(sf).toLowerCase() === key);
  }

  /**
   * Stores the selected channel list and applies highlighting if the SVG already exists.
   */
  public override setSelectedChannels(c: Channel4Display[]){
    this.pendingSelectedChannels = c;
    super.setSelectedChannels(c);
    if (c != null) {
      Promise.all(c.map(ch => {
        return ch ? this.resolveList(ch, 'Port4Display') : Promise.resolve([]);
      })).then(() => {
        this.applySelectedChannels();
      }).catch(() => {});
    }
    this.applySelectedChannels();
    setTimeout(() => this.applySelectedChannels(), 0);
  }

  private isChannelSelected(channel: Channel4Display, channelId: string): boolean {
    const selected = this.pendingSelectedChannels || [];
    if (selected.length === 0) return false;
    const targetKey = this.getChannelPortKey(channel);
    for (const ch of selected) {
      if (!ch) continue;
      if (ch === channel) return true;
      if (this.getLogicalChannelId(ch) === channelId) return true;
      const k = this.getChannelPortKey(ch);
      if (k && targetKey && k === targetKey) return true;
      if (ch.getChannelLabel() && channel.getChannelLabel() && ch.getChannelLabel() === channel.getChannelLabel()) return true;
    }
    return false;
  }

  private applySelectedChannels() {
    this.channelSvgMap.forEach((data, id) => {
      let isSelected = this.isChannelSelected(data.channel, id);
      data.elements.forEach(el => {
        if (isSelected) {
          this.markElement(el, data.channel.getLineColorHover());
        } else {
          this.unmarkElement(el, data.channel.getLineColor());
        }
      });
    });
  }

  /**
   * Stores the selected port list and applies highlighting if the SVG already exists.
   */
  public override setSelectedPorts(p: Port4Display[]){
    this.pendingSelectedPorts = p;
    super.setSelectedPorts(p);
    this.applySelectedPorts();
    setTimeout(() => this.applySelectedPorts(), 0);
  }

  private applySelectedPorts() {
    const p = this.pendingSelectedPorts;
    if (p == null || this.portSvgMap.size === 0){
      return;
    }
    this.portSvgMap.forEach((entries, key) => {
      for (const value of entries) {
        if (this.isPortSelected(value.p, key)) {
          this.markElement(value.element, value.p.getBorderColorHover());
        } else {
          this.unmarkElement(value.element, value.p.getBorderColor());
        }
      }
    })
  }

  /**
   * Whether the port rendered under renderKey ("<owner>.<port>") is selected. A selected port without
   * owner ("?.<port>") matches every port of that name, a selected port with owner only that one.
   */
  private isPortSelected(p: Port4Display, renderKey: string = this.getPortKey(p)): boolean {
    const selected = this.pendingSelectedPorts || [];
    return selected.some(sp => {
      if (sp == null) return false;
      const key = this.getPortKey(sp);
      if (key === renderKey) return true;
      return key.startsWith('?.') && sp.getName() === p.getName();
    });
  }

  private getRenderedPortKey(owner: Function4Display, port: Port4Display): string {
    return (owner && owner.getName() ? owner.getName() : '?') + '.' + port.getName();
  }

  /**
   * Ensures the current viewbox stays within the boundaries of the original diagram.
   */
  private constrainViewBox() {
    if (this.currentViewBox.w > this.originalViewBox.w) {
      this.currentViewBox.w = this.originalViewBox.w;
    }
    if (this.currentViewBox.h > this.originalViewBox.h) {
      this.currentViewBox.h = this.originalViewBox.h;
    }
    if (this.currentViewBox.x < this.originalViewBox.x) {
      this.currentViewBox.x = this.originalViewBox.x;
    } else if (this.currentViewBox.x + this.currentViewBox.w > this.originalViewBox.x + this.originalViewBox.w) {
      this.currentViewBox.x = this.originalViewBox.x + this.originalViewBox.w - this.currentViewBox.w;
    }
    if (this.currentViewBox.y < this.originalViewBox.y) {
      this.currentViewBox.y = this.originalViewBox.y;
    } else if (this.currentViewBox.y + this.currentViewBox.h > this.originalViewBox.y + this.originalViewBox.h) {
      this.currentViewBox.y = this.originalViewBox.y + this.originalViewBox.h - this.currentViewBox.h;
    }
  }

  /**
   * Attaches mouse and wheel listeners to the SVG for panning and zooming.
   * Also creates the zoom instruction overlay and the reset home button.
   */
  private attachPanListeners() {
    if (this.panListenersAttached) return;
    const svg = this.container.nativeElement;
    const parent = svg.parentElement;

    // Zoom instruction overlay
    const overlay = document.createElement('div');
    overlay.style.position = 'absolute';
    overlay.style.top = '20px';
    overlay.style.left = '50%';
    overlay.style.transform = 'translateX(-50%)';
    overlay.style.padding = '8px 16px';
    overlay.style.borderRadius = '20px';
    overlay.style.backgroundColor = 'rgba(0, 0, 0, 0.7)';
    overlay.style.color = 'white';
    overlay.style.fontSize = '14px';
    overlay.style.fontFamily = 'sans-serif';
    overlay.style.pointerEvents = 'none';
    overlay.style.opacity = '0';
    overlay.style.transition = 'opacity 0.3s ease';
    overlay.style.zIndex = '10';
    overlay.innerText = 'Use "Ctrl" + scroll to zoom';

    // Optional Home/Reset Button
    let resetBtn = parent?.querySelector('.reset-pan-btn') as HTMLButtonElement;
    if (this.isShowResetButton() !== false) {
      if (parent && !resetBtn) {
        if (getComputedStyle(parent).position === 'static') {
          parent.style.position = 'relative';
        }
        resetBtn = document.createElement('button');
        resetBtn.className = 'reset-pan-btn';
        resetBtn.innerHTML = '&#8962;';
        resetBtn.title = 'Reset view';
        resetBtn.style.position = 'absolute';
        resetBtn.style.bottom = '20px';
        resetBtn.style.right = '20px';
        resetBtn.style.width = '32px';
        resetBtn.style.height = '32px';
        resetBtn.style.borderRadius = '4px';
        resetBtn.style.border = '1px solid #ccc';
        resetBtn.style.backgroundColor = FunctionDisplay.canvasColor;
        resetBtn.style.color = FunctionDisplay.textColor;
        resetBtn.style.cursor = 'pointer';
        resetBtn.style.boxShadow = '0 2px 4px rgba(0,0,0,0.1)';
        resetBtn.style.zIndex = '10';
        resetBtn.style.display = 'flex';
        resetBtn.style.alignItems = 'center';
        resetBtn.style.justifyContent = 'center';
        resetBtn.style.fontSize = '18px';

        resetBtn.addEventListener('click', (e) => {
          e.stopPropagation();
          this.currentViewBox = { ...this.originalViewBox };
          svg.setAttribute('viewBox', `${this.currentViewBox.x} ${this.currentViewBox.y} ${this.currentViewBox.w} ${this.currentViewBox.h}`);
        });
        parent.appendChild(resetBtn);
      }
    } else if (resetBtn && parent) {
      parent.removeChild(resetBtn);
    }

    if (parent) {
      if (getComputedStyle(parent).position === 'static') {
        parent.style.position = 'relative';
      }
      parent.appendChild(overlay);
    }

    let overlayTimeout: any;
    const showOverlay = () => {
      overlay.style.opacity = '1';
      clearTimeout(overlayTimeout);
      overlayTimeout = setTimeout(() => {
        overlay.style.opacity = '0';
      }, 800);
    };

    // Panning logic
    svg.addEventListener('mousedown', (e: MouseEvent) => {
      e.preventDefault();
      this.isPanning = true;
      this.hasDragged = false;
      this.startPanClient = { x: e.clientX, y: e.clientY };
      this.startViewBox = { x: this.currentViewBox.x, y: this.currentViewBox.y };
      svg.style.cursor = 'grabbing';
    });

    svg.addEventListener('mousemove', (e: MouseEvent) => {
      if (!this.isPanning) return;
      const dx = e.clientX - this.startPanClient.x;
      const dy = e.clientY - this.startPanClient.y;

      // Minimum threshold to distinguish click from drag
      if (Math.abs(dx) > 3 || Math.abs(dy) > 3) {
        this.hasDragged = true;
      }

      if (this.hasDragged) {
        const rect = svg.getBoundingClientRect();
        const ratio = Math.max(this.currentViewBox.w / rect.width, this.currentViewBox.h / rect.height);
        this.currentViewBox.x = this.startViewBox.x - (dx * ratio);
        this.currentViewBox.y = this.startViewBox.y - (dy * ratio);
        this.constrainViewBox();
        svg.setAttribute('viewBox', `${this.currentViewBox.x} ${this.currentViewBox.y} ${this.currentViewBox.w} ${this.currentViewBox.h}`);
      }
    });

    const endPan = () => {
      if (this.isPanning) {
        this.isPanning = false;
        svg.style.cursor = 'default';
        // Delay resetting hasDragged to prevent triggering click events right after drag
        setTimeout(() => { this.hasDragged = false; }, 50);
      }
    };

    svg.addEventListener('mouseup', endPan);
    svg.addEventListener('mouseleave', endPan);

    // Zooming logic
    svg.addEventListener('wheel', (e: WheelEvent) => {
      if (!e.ctrlKey && !e.metaKey) {
        showOverlay();
        return;
      }
      e.preventDefault();
      const zoomFactor = e.deltaY > 0 ? 1.1 : 0.9;
      const rect = svg.getBoundingClientRect();
      const ratio = Math.max(this.currentViewBox.w / rect.width, this.currentViewBox.h / rect.height);
      const mouseSvgX = this.currentViewBox.x + (e.clientX - rect.left) * ratio;
      const mouseSvgY = this.currentViewBox.y + (e.clientY - rect.top) * ratio;

      this.currentViewBox.w *= zoomFactor;
      this.currentViewBox.h *= zoomFactor;
      this.currentViewBox.x += (mouseSvgX - this.currentViewBox.x) * (1 - zoomFactor);
      this.currentViewBox.y += (mouseSvgY - this.currentViewBox.y) * (1 - zoomFactor);
      this.constrainViewBox();
      svg.setAttribute('viewBox', `${this.currentViewBox.x} ${this.currentViewBox.y} ${this.currentViewBox.w} ${this.currentViewBox.h}`);
    });

    this.panListenersAttached = true;
  }

  ngOnInit() {
  }

  private generateID (): string {
    return Math.random().toString(36).substring(2, 15) + Math.random().toString(36).substring(2, 15);
  }

  /**
   * Adds a transparent wrapper around the root function to ensure it is layouted
   * correctly as a child of a containing system.
   */
  private addWrapper(funk: Function4Display): Function4Display {
    const wrapper = new Function4Display();
    wrapper.setName(FunctionDisplay.wrapperId);
    // The wrapper never leaves this component: its lists are only read via the cache.
    this.setCachedList(wrapper, 'SubFunction', [funk]);
    this.setCachedList(wrapper, 'In', []);
    this.setCachedList(wrapper, 'Out', []);
    this.setCachedList(wrapper, 'StateLabels', []);
    return wrapper;
  }

  /** Largest number of function boxes drawn at once before deeper levels are cut off. */
  private static readonly MAX_BOXES = 24;

  /**
   * Number of levels below the displayed root that are drawn. Formerly fixed to one level, which
   * hid every function from the third level on. Now as many complete levels are drawn as fit into
   * MAX_BOXES boxes (at least one level): small structures are shown completely, large ones stay
   * readable, and cut-off boxes announce their hidden sub-functions. The argument is the wrapper
   * node, whose single child is the displayed root. Design rule DR11 of the thesis (box budget
   * deeper levels by drill-down [Shn96] [ISA15, cl. 6.3]).
   */
  private maxDepthFor(wrapped: Function4Display): number {
    let level: Function4Display[] = [wrapped];
    let boxes = 0;
    let depth = -1;
    while (level.length > 0) {
      const next: Function4Display[] = [];
      for (const f of level) {
        if (f) {
          next.push(...this.getCachedList<Function4Display>(f, 'SubFunction').filter(s => s != null));
        }
      }
      if (next.length === 0) break;
      boxes += next.length;
      // the root itself (depth 0 of the wrapper's children) is always drawn
      if (depth >= 0 && boxes > FunctionDisplay.MAX_BOXES) break;
      depth++;
      level = next;
    }
    // funk2elkfunk counts the wrapper as level 0; at least root plus one level
    return Math.max(1, depth);
  }

  /**
   * Recursively transforms the CD function model into an intermediate ELK-friendly format.
   * Calculates ports and logical connections.
   */
  private funk2elkfunk(funk: Function4Display, depth: number): Funktion4Elk {
    let ret : Funktion4Elk = {name: funk.getName(), parts: null, connections: null, ports:null, self:funk};
    let ports: Port4Elk[] = this.getTransformedPorts(funk, ret);

    // Base case for recursion: the sub-functions below the displayed depth are counted, so that
    // the box can announce them instead of silently looking like a leaf function
    if (depth < 0){
      const hidden = funk != null ? this.getCachedList<Function4Display>(funk, 'SubFunction').length : 0;
      return {name: funk.getName(), parts: [], connections: [], ports:ports, self:funk, hiddenSubFunctions: hidden};
    }

    let subports : Port4Elk[] = [];
    let subfunkElks : Funktion4Elk[] = [];
    if (funk != null) {
      const subList: Function4Display[] = this.getCachedList<Function4Display>(funk, 'SubFunction');
      for (let sf of subList) {
        let sfelk = this.funk2elkfunk(sf, depth - 1);
        subfunkElks.push(sfelk);
        subports.push(...this.getTransformedPorts(sf, sfelk));
      }
    }

    // Calculate logical connections between ports in this level
    let connections : [Port4Elk,Port4Elk][] = [];
    for(let port of ports){
      if (port.self.getChannel4Display()) {
        const innerPorts: Port4Display[] = this.getCachedList<Port4Display>(port.self.getChannel4Display(), 'Port4Display');
        for (let innerPort of innerPorts){
          if (!this.portElkMap.has(innerPort)) continue;
          for (let innerPortElk of this.portElkMap.get(innerPort)) {
            // Check for connections between this function's ports and its children's ports
            if (innerPortElk.isIn && subports.includes(innerPortElk)){
              connections.push([port, innerPortElk]);
              this.connectionMap.set(this.portsToString(port, innerPortElk), port.self.getChannel4Display());
            }
            if (!innerPortElk.isIn && subports.includes(innerPortElk) && innerPortElk != port){
              connections.push([innerPortElk,port])
              this.connectionMap.set(this.portsToString(innerPortElk, port), port.self.getChannel4Display());
            }
          }
        }
      }

      // Connections between ports of the same level (sibling connections)
      for(let toPort of ports){
        const toPorts: Port4Display[] = toPort.self.getChannel4Display() ? this.getCachedList<Port4Display>(toPort.self.getChannel4Display(), 'Port4Display') : [];
        if (toPort != port && port.isIn && !toPort.isIn && toPort.self.getChannel4Display() && toPorts.includes(port.self)){
          connections.push([port,toPort]);
          this.connectionMap.set(this.portsToString(port, toPort), port.self.getChannel4Display());
        }
      }
    }

    // Connections from children's output ports to other sibling children's input ports
    for(let port of subports){
      if (!port.isIn && port.self.getChannel4Display()){
        const toPortList: Port4Display[] = this.getCachedList<Port4Display>(port.self.getChannel4Display(), 'Port4Display');
        for (let toPort of toPortList){
          if (!this.portElkMap.has(toPort)){
            continue;
          }
          for (let toPortElk of this.portElkMap.get(toPort)) {
            if (toPortElk.isIn && subports.includes(toPortElk)){
              connections.push([port, toPortElk]);
              this.connectionMap.set(this.portsToString(port, toPortElk), port.self.getChannel4Display())
            }
          }
        }
      }
    }
    ret.ports = ports;
    ret.parts = subfunkElks;
    ret.connections = connections
    return ret;
  }

  /**
   * Extracts and transforms input/output ports from a CD function.
   */
  private getTransformedPorts(funk : Function4Display, elkfunk: Funktion4Elk) : Port4Elk[] {
    let ports : Port4Elk[] = [];
    if (funk != null) {
      const inList: Port4Display[] = this.getCachedList<Port4Display>(funk, 'In');
      ports.push(...inList.map(p => {
        let ret = {id:funk.getName() + '.' + p.getName(), isIn: true, funktion:elkfunk, self:p}
        if (!this.portElkMap.has(p)) this.portElkMap.set(p, []);
        this.portElkMap.get(p).push(ret);
        return ret;
      }));
    }
    if (funk != null) {
      const outList: Port4Display[] = this.getCachedList<Port4Display>(funk, 'Out');
      ports.push(...outList.map(p => {
        let ret = {id: funk.getName() + '.' + p.getName(), isIn: false, funktion: elkfunk, self: p}
        if (!this.portElkMap.has(p)) this.portElkMap.set(p, []);
        this.portElkMap.get(p).push(ret);
        return ret;
      }));
    }
    return ports;
  }

  /**
   * Final transformation of the intermediate model into the ELK JS format
   * which includes specific layouting hints.
   */
  public transform(part: Funktion4Elk){
    const labelLines = this.getCachedList<string>(part.self, 'StateLabels').length + ((part.hiddenSubFunctions ?? 0) > 0 ? 1 : 0);
    const topLabel = part.parts.length > 0 || labelLines > 0;
    return {
      id: part.name,
      labels: [{
        text: part.name, height: 8, width: part.name.length * 7, layoutOptions: {
          ...(topLabel ? { 'elk.nodeLabels.placement': "[H_CENTER, V_TOP, INSIDE]" } : {})
        },
      }],
      ports: part.ports.map(p => ({
        layoutOptions: {
          'elk.port.side': p.isIn  ? 'WEST' : 'EAST',
        },
        id: p.id,
        width: 20,
        height: 20,
        title: `${p.id}`,
        direction: p.isIn? 'IN': 'OUT',
        labels: [{ text: p.id.split('.').pop(), height: 17.5, width: p.id.length * 7.4, hasChildren: part.parts.length > 0, }],
        port4display: p.self
      })),
      edges: part.connections.map(c => ({
        id: `${this.generateIDAndLinkToChannel(c[0], c[1])}`, sources: [c[0].id], targets: [c[1].id],
        channel4Display: c[0].self.getChannel4Display()
      })),
      children: part.parts.map(p => this.transform(p)),
      width: 240,
      height: Math.max(180, 60 + labelLines * 14),
      layoutOptions: {
        'org.eclipse.elk.portConstraints': 'FIXED_SIDE',
        "elk.alignment": "TOP",
        ...(topLabel ? { 'elk.nodeLabels.placement': "[H_CENTER, V_TOP, INSIDE]" } : {})
      },
      funktion4display: part.self,
      hiddenSubFunctions: part.hiddenSubFunctions ?? 0
    }
  }

  /**
   * Recursively renders the layouted ELK nodes as SVG elements.
   * This includes the boxes, labels, ports, images, burger menus, and connection lines.
   */
  public renderNode(node) {
    let svgNS = "http://www.w3.org/2000/svg";
    let g = document.createElementNS(svgNS, "g");
    if (!node.funktion4display.isVisible()) {
      return g;
    }

    let isWrapper = node.id === FunctionDisplay.wrapperId;
    g.setAttribute("transform", `translate(${node.x || 0}, ${node.y || 0})`);
    g.setAttribute("opacity", "1");

    // Main rectangle for the component
    let rect = document.createElementNS(svgNS, "rect");
    rect.setAttribute("id", `function-${node.id}`);
    rect.setAttribute("data-system", node.id);
    rect.setAttribute("x", "0");
    rect.setAttribute("y", "0");
    rect.setAttribute("width", `${node.width}`);
    rect.setAttribute("height", `${node.height}`);

    if (isWrapper) {
      FunctionDisplay.paint(rect, "fill", "transparent");
      FunctionDisplay.paint(rect, "stroke", "transparent");
      g.appendChild(rect);
    } else {
      FunctionDisplay.paint(rect, "fill", `${node.funktion4display.getBackgroundColor()}`);
      FunctionDisplay.paint(rect, "stroke", `${node.funktion4display.getBorderColor()}`);
      // DR4, Pahl & Beitz [PBFG07, Fig. 2.4]: system boundary dash-dotted, auxiliary function dashed
      const borderDash = FunctionDisplay.borderDashArray(node.funktion4display.getBorderStyle());
      if (borderDash) {
        rect.setAttribute("stroke-dasharray", borderDash);
      }

      // Interaction listeners
      rect.addEventListener('click', () => this.functionClicked(node.funktion4display));
      rect.addEventListener('contextmenu', (e) => this.showContextMenu(e as MouseEvent, node.funktion4display));
      rect.addEventListener('mouseover', () => this.functionHovered(node.funktion4display));
      rect.addEventListener('mouseout', () => this.functionMouseouted(node.funktion4display));

      // Handle programmatic and mouse selection highlighting
      if (this.isFunctionSelected(node.funktion4display)){
        this.markElement(rect, node.funktion4display.getBorderColorHover());
      }
      rect.addEventListener('mouseover', () => {
        this.markElement(rect, node.funktion4display.getBorderColorHover());
      })
      rect.addEventListener('mouseout', () => {
        if (!this.isFunctionSelected(node.funktion4display)){
          this.unmarkElement(rect, node.funktion4display.getBorderColor());
        }
      })

      this.functionSvgMap.set(this.getFunctionKey(node.funktion4display), {element: rect, f: node.funktion4display});
      g.appendChild(rect);

      // Render optional Image/Icon - Rendered before labels so labels are on top
      if (!isWrapper && node.funktion4display.getImageUrl()) {
        const img = document.createElementNS(svgNS, "image");
        img.setAttribute("href", node.funktion4display.getImageUrl());

        // Increase size: 75% of node height
        const imgSize = node.height * 0.75;
        // Center horizontally
        img.setAttribute("x", `${(node.width - imgSize) / 2}`);
        // Position slightly lower to leave space for the title at the top
        img.setAttribute("y", `${(node.height - imgSize) / 2 + 15}`);
        img.setAttribute("width", `${imgSize}`);
        img.setAttribute("height", `${imgSize}`);
        (img as SVGElement).style.cssText += "pointer-events: none; opacity: 0.9;";
        g.appendChild(img);
      }

      // Render optional Burger Menu Icon for context actions
      const actions = this.getContextMenuActions() || [];
      if (!isWrapper && this.isShowBurgerMenu() !== false && actions.length > 0) {
        const burgerG = document.createElementNS(svgNS, "g");
        burgerG.setAttribute("class", "burger-menu-icon");
        (burgerG as SVGElement).style.cssText += "cursor: pointer;";

        const hitArea = document.createElementNS(svgNS, "rect");
        hitArea.setAttribute("x", `${node.width - 25}`);
        hitArea.setAttribute("y", "5");
        hitArea.setAttribute("width", "20");
        hitArea.setAttribute("height", "20");
        FunctionDisplay.paint(hitArea, "fill", "transparent");
        burgerG.appendChild(hitArea);

        for (let i = 0; i < 3; i++) {
          const line = document.createElementNS(svgNS, "line");
          line.setAttribute("x1", `${node.width - 22}`);
          line.setAttribute("y1", `${10 + i * 5}`);
          line.setAttribute("x2", `${node.width - 8}`);
          line.setAttribute("y2", `${10 + i * 5}`);
          FunctionDisplay.paint(line, "stroke", "#666");
          line.setAttribute("stroke-width", "2");
          line.setAttribute("stroke-linecap", "round");
          burgerG.appendChild(line);
        }

        burgerG.addEventListener('click', (e) => {
          e.stopPropagation();
          this.showContextMenu(e as MouseEvent, node.funktion4display);
        });
        burgerG.addEventListener('mouseover', () => {
          burgerG.querySelectorAll('line').forEach(l => FunctionDisplay.paint(l, "stroke", '#000'));
        });
        burgerG.addEventListener('mouseout', () => {
          burgerG.querySelectorAll('line').forEach(l => FunctionDisplay.paint(l, "stroke", '#666'));
        });

        g.appendChild(burgerG);
      }

      // Component Labels
      for (let label of node.labels ?? []) {
        let text = document.createElementNS(svgNS, "text");
        text.setAttribute("x", `${label.x}`);
        text.setAttribute("y", `${label.y}`);
        text.setAttribute("font-size", "12");
        // Add white outline for better readability on images; disable pointer events so clicks reach the node rect
        (text as SVGElement).style.cssText += "paint-order: stroke; stroke: var(--color-surface, #fdfdfd); stroke-width: 3px; fill: var(--text-main, #333); stroke-linecap: round; stroke-linejoin: round; font-weight: bold; pointer-events: none;";
        text.textContent = label.text;
        g.appendChild(text);
      }

      // State value labels inside the node (bottom-left area)
      const stateLabels: string[] = this.getCachedList<string>(node.funktion4display, 'StateLabels');
      const stateLabelsGroup = document.createElementNS(svgNS, "g");
      stateLabelsGroup.setAttribute("class", "state-labels-group");
      stateLabelsGroup.setAttribute("data-function-key", this.getFunctionKey(node.funktion4display));
      const stateTexts: SVGTextElement[] = [];

      stateTexts.push(...this.drawStateLabels(stateLabelsGroup, node, stateLabels));
      this.functionStateLabelsMap.set(this.getFunctionKey(node.funktion4display), {
        group: stateLabelsGroup,
        node: node,
        texts: stateTexts
      });
      g.appendChild(stateLabelsGroup);

      // Port rendering
      let incomingPortsG = document.createElementNS(svgNS, "g");
      incomingPortsG.setAttribute("class", "incoming-ports");
      let outgoingPortsG = document.createElementNS(svgNS, "g");
      outgoingPortsG.setAttribute("class", "outgoing-ports");
      for (let port of node.ports ?? []) {
        if (!port.port4display.isVisible()) continue;
        let portG = document.createElementNS(svgNS, "g");
        portG.setAttribute("transform", `translate(${port.x}, ${port.y})`);
        let portRect = document.createElementNS(svgNS, "rect");
        portRect.setAttribute("class", "port");
        portRect.setAttribute("data-port", port.id);
        portRect.setAttribute("x", "0");
        portRect.setAttribute("y", "0");
        portRect.setAttribute("width", `${port.width}`);
        portRect.setAttribute("height", `${port.height}`);
        FunctionDisplay.paint(portRect, "fill", `${port.port4display.getBackgroundColor()}`);
        FunctionDisplay.paint(portRect, "stroke", `${port.port4display.getBorderColor()}`);

        portRect.addEventListener('click', () => this.portClicked(port.port4display));
        portRect.addEventListener('mouseover', () => this.portHovered(port.port4display));
        portRect.addEventListener('mouseout', () => this.portMouseouted(port.port4display));

        const renderKey = this.getRenderedPortKey(node.funktion4display, port.port4display);
        if (this.isPortSelected(port.port4display, renderKey)) {
          this.markElement(portRect, port.port4display.getBorderColorHover());
        }
        portRect.addEventListener('mouseover', () => {
          this.markElement(portRect, port.port4display.getBorderColorHover());
        });
        portRect.addEventListener('mouseout', () => {
          if (!this.isPortSelected(port.port4display, renderKey)) {
            this.unmarkElement(portRect, port.port4display.getBorderColor());
          }
        });
        if (!this.portSvgMap.has(renderKey)) {
          this.portSvgMap.set(renderKey, []);
        }
        this.portSvgMap.get(renderKey).push({element: portRect, p: port.port4display});
        portG.appendChild(portRect);

        let title = document.createElementNS(svgNS, "title");
        title.textContent = port.title;
        portG.appendChild(title);

        // Arrow indicator inside port
        let path = document.createElementNS(svgNS, "path");
        FunctionDisplay.paint(path, "fill", "none");
        FunctionDisplay.paint(path, "stroke", `${port.port4display.getBorderColor()}`);
        path.setAttribute("stroke-miterlimit", "10");
        path.setAttribute("pointer-events", "none");
        path.setAttribute("d", "M 0 -5 L 5 0 L 0 5 M 5 0 L -5 0");
        path.setAttribute("transform", "translate(10, 10)");
        portG.appendChild(path);

        // Port Labels
        for (let label of port.labels ?? []) {
          if (!port.port4display.isLabelVisible()) continue;
          let text = document.createElementNS(svgNS, "text");
          let isOut = port.direction === "OUT";
          text.setAttribute("text-anchor", isOut ? "end" : "start");
          text.setAttribute("x", `${isOut ? -10 : port.width + 5}`);
          text.setAttribute("y", `${label.hasChildren ? label.y : 14}`);
          text.setAttribute("font-family", "Menlo, Monaco, Courier New, monospace");
          text.setAttribute("font-size", "12");
          (text as SVGElement).style.cssText += "cursor: pointer;";
          text.textContent = label.text;
          text.addEventListener('click', (e) => { e.stopPropagation(); this.portClicked(port.port4display); });
          text.addEventListener('mouseover', () => this.portHovered(port.port4display));
          text.addEventListener('mouseout', () => this.portMouseouted(port.port4display));
          portG.appendChild(text);
        }
        if (port.direction === "OUT") outgoingPortsG.appendChild(portG);
        else incomingPortsG.appendChild(portG);
      }
      g.appendChild(incomingPortsG);
      g.appendChild(outgoingPortsG);
    }

    // Edge (Channel) rendering
    for (let edge of node.edges ?? []) {
      if (!edge.channel4Display.isVisible()) continue;
      let channelId = this.getLogicalChannelId(edge.channel4Display);
      if (!this.channelSvgMap.has(channelId)) {
        this.channelSvgMap.set(channelId, { elements: new Set<Element>(), groups: new Set<Element>(), channel: edge.channel4Display, labels: [] });
      }
      for (let section of edge.sections) {
        let edgeGroup = document.createElementNS(svgNS, "g");
        this.channelSvgMap.get(channelId)?.groups.add(edgeGroup);

        // Visible line (DR4). The line style encodes the type of flow as in the function structure
        // notation of Pahl & Beitz [PBFG07, Fig. 2.4]: energy = thin solid line, material = hollow
        // double line, signals = dashed line. Color then only has to separate individual flows.
        const lineStyle = edge.channel4Display.getLineStyle() ?? "solid";
        const baseWidth = lineStyle === "double" ? 4 : 1;
        let polyline = document.createElementNS(svgNS, "polyline");
        polyline.setAttribute("id", edge.id);
        polyline.setAttribute("points", `${section.startPoint.x},${section.startPoint.y} ${(section.bendPoints ?? []).map(p => `${p.x},${p.y}`).join(" ")} ${section.endPoint.x},${section.endPoint.y}`);
        FunctionDisplay.paint(polyline, "stroke", `${edge.channel4Display.getLineColor()}`);
        polyline.setAttribute("stroke-width", `${baseWidth}`);
        polyline.setAttribute("data-base-width", `${baseWidth}`);
        if (lineStyle === "dashed") {
          polyline.setAttribute("stroke-dasharray", "6 4");
        }
        FunctionDisplay.paint(polyline, "fill", "none");
        this.channelSvgMap.get(channelId)?.elements.add(polyline);

        // Double line: a thin line in the canvas color on top of the thick one leaves two
        // parallel strokes. Not registered in channelSvgMap, so hovering only recolors the outline.
        let innerPolyline: Element = null;
        if (lineStyle === "double") {
          innerPolyline = document.createElementNS(svgNS, "polyline");
          innerPolyline.setAttribute("points", polyline.getAttribute("points"));
          FunctionDisplay.paint(innerPolyline, "stroke", FunctionDisplay.canvasColor);
          innerPolyline.setAttribute("stroke-width", "1.6");
          FunctionDisplay.paint(innerPolyline, "fill", "none");
          innerPolyline.setAttribute("pointer-events", "none");
        }

        // Transparent thick hit area for easier clicking
        let hiddenPolyline = document.createElementNS(svgNS, "polyline");
        hiddenPolyline.setAttribute("points", `${section.startPoint.x},${section.startPoint.y} ${(section.bendPoints ?? []).map(p => `${p.x},${p.y}`).join(" ")} ${section.endPoint.x},${section.endPoint.y}`);
        FunctionDisplay.paint(hiddenPolyline, "stroke", "transparent");
        hiddenPolyline.setAttribute("stroke-width", "15");
        FunctionDisplay.paint(hiddenPolyline, "fill", "none");

        const markAll = () => {
          let mapEntry = this.channelSvgMap.get(channelId);
          mapEntry?.elements.forEach(el => this.markElement(el, edge.channel4Display.getLineColorHover()));
          // Move group to the end of parent to bring it to front
          mapEntry?.groups.forEach(grp => { if (grp.parentNode) grp.parentNode.appendChild(grp); });
        };
        const unmarkAll = () => {
          let selectedIds = (this.getSelectedChannels() || []).map(c => this.getLogicalChannelId(c));
          if (!selectedIds.includes(channelId)) {
            this.channelSvgMap.get(channelId)?.elements.forEach(el => this.unmarkElement(el, edge.channel4Display.getLineColor()));
          }
        };

        polyline.addEventListener('click', (e) => { e.stopPropagation(); this.channelClicked(edge.channel4Display); });
        polyline.addEventListener('mouseover', () => { markAll(); this.channelHovered(edge.channel4Display); });
        polyline.addEventListener('mouseout', () => { unmarkAll(); this.channelMouseouted(edge.channel4Display); });
        hiddenPolyline.addEventListener('click', (e) => { e.stopPropagation(); this.channelClicked(edge.channel4Display); });
        hiddenPolyline.addEventListener('mouseover', () => { markAll(); this.channelHovered(edge.channel4Display); });
        hiddenPolyline.addEventListener('mouseout', () => { unmarkAll(); this.channelMouseouted(edge.channel4Display); });

        edgeGroup.appendChild(polyline);
        if (innerPolyline) {
          edgeGroup.appendChild(innerPolyline);
        }
        edgeGroup.appendChild(hiddenPolyline);

        // Arrow head
        let path = document.createElementNS(svgNS, "path");
        path.setAttribute("d", "M 0 0 L -7 -3.5 L -5.25 0 L -7 3.5 Z");
        path.setAttribute("transform", `translate(${section.endPoint.x - 1},${section.endPoint.y})`);
        FunctionDisplay.paint(path, "fill", `${edge.channel4Display.getLineColor()}`);
        FunctionDisplay.paint(path, "stroke", `${edge.channel4Display.getLineColor()}`);
        (path as SVGElement).style.cssText += "cursor: pointer;";
        path.addEventListener('click', (e) => { e.stopPropagation(); this.channelClicked(edge.channel4Display); });
        path.addEventListener('mouseover', () => { markAll(); this.channelHovered(edge.channel4Display); });
        path.addEventListener('mouseout', () => { unmarkAll(); this.channelMouseouted(edge.channel4Display); });
        this.channelSvgMap.get(channelId)?.elements.add(path);
        edgeGroup.appendChild(path);

        // Channel value label: placed on the longest segment of the edge
        const edgeLabel: string = edge.channel4Display.getChannelLabel() ?? '';
        if (edgeLabel && edgeLabel.trim().length > 0) {
          const allPoints = [section.startPoint, ...(section.bendPoints ?? []), section.endPoint];
          // Find the longest segment to place the label on
          let bestIdx = 0;
          let bestLen = 0;
          for (let si = 0; si < allPoints.length - 1; si++) {
            const dx = allPoints[si + 1].x - allPoints[si].x;
            const dy = allPoints[si + 1].y - allPoints[si].y;
            const len = Math.sqrt(dx * dx + dy * dy);
            if (len > bestLen) { bestLen = len; bestIdx = si; }
          }
          const p0 = allPoints[bestIdx];
          const p1 = allPoints[bestIdx + 1];
          const midX = (p0.x + p1.x) / 2;
          const midY = (p0.y + p1.y) / 2;
          const dx = p1.x - p0.x;
          const dy = p1.y - p0.y;
          const isHorizontal = Math.abs(dx) >= Math.abs(dy);
          const fontSize = 10;
          const bgH = fontSize + 4;
          const bgW = edgeLabel.length * 6 + 8;
          // For horizontal edges: place label above the line; for vertical: place to the right
          const offsetX = isHorizontal ? 0 : bgW / 2 + 4;
          const offsetY = isHorizontal ? -(bgH / 2 + 4) : 0;
          let edgeLabelBg = document.createElementNS(svgNS, "rect");
          edgeLabelBg.setAttribute("x", `${midX - bgW / 2 + offsetX}`);
          edgeLabelBg.setAttribute("y", `${midY - bgH / 2 + offsetY}`);
          edgeLabelBg.setAttribute("width", `${bgW}`);
          edgeLabelBg.setAttribute("height", `${bgH}`);
          FunctionDisplay.paint(edgeLabelBg, "fill", FunctionDisplay.canvasColor);
          edgeLabelBg.setAttribute("opacity", "0.85");
          edgeLabelBg.setAttribute("rx", "2");
          (edgeLabelBg as SVGElement).style.cssText += "cursor: pointer;";
          edgeLabelBg.addEventListener('click', (e) => { e.stopPropagation(); this.channelClicked(edge.channel4Display); });
          edgeLabelBg.addEventListener('mouseover', () => { markAll(); this.channelHovered(edge.channel4Display); });
          edgeLabelBg.addEventListener('mouseout', () => { unmarkAll(); this.channelMouseouted(edge.channel4Display); });
          edgeGroup.appendChild(edgeLabelBg);
          let edgeLabelText = document.createElementNS(svgNS, "text");
          edgeLabelText.setAttribute("x", `${midX + offsetX}`);
          edgeLabelText.setAttribute("y", `${midY + fontSize / 2 - 1 + offsetY}`);
          edgeLabelText.setAttribute("text-anchor", "middle");
          edgeLabelText.setAttribute("font-size", `${fontSize}`);
          edgeLabelText.setAttribute("font-family", "Menlo, Monaco, Courier New, monospace");
          FunctionDisplay.paint(edgeLabelText, "fill", FunctionDisplay.textColor);
          (edgeLabelText as SVGElement).style.cssText += "cursor: pointer;";
          edgeLabelText.addEventListener('click', (e) => { e.stopPropagation(); this.channelClicked(edge.channel4Display); });
          edgeLabelText.addEventListener('mouseover', () => { markAll(); this.channelHovered(edge.channel4Display); });
          edgeLabelText.addEventListener('mouseout', () => { unmarkAll(); this.channelMouseouted(edge.channel4Display); });
          edgeLabelText.textContent = edgeLabel;
          edgeGroup.appendChild(edgeLabelText);

          const chEntry = this.channelSvgMap.get(channelId);
          if (chEntry) {
            chEntry.labels.push({
              bg: edgeLabelBg as SVGRectElement,
              text: edgeLabelText as SVGTextElement,
              midX, midY, offsetX, offsetY, fontSize
            });
          }
        }

        g.appendChild(edgeGroup);
      }
    }

    // Recursively render children
    for (let child of node.children ?? []) {
      g.appendChild(this.renderNode(child));
    }
    return g;
  }

  /**
   * Listens for clicks on the background wrapper to trigger the outsideClick event.
   */
  public addOutsideClickListener(){
    let element = document.getElementById('function-' + FunctionDisplay.wrapperId);
    if (element) {
      element.addEventListener('click', () => this.outsideClicked())
    }
  }

  // --- Event Dispatchers ---

  public functionClicked(f: Function4Display){
    if (this.hasDragged) return;
    this.closeContextMenu();
    if (this.getFunctionClick()) this.getFunctionClick()(f);
  }

  public functionHovered(f: Function4Display){
    if (this.getFunctionMouseover()) this.getFunctionMouseover()(f);
  }

  public functionMouseouted(f: Function4Display){
    if (this.getFunctionMouseout()) this.getFunctionMouseout()(f);
  }

  /**
   * Opens the context menu at the current mouse position.
   */
  private showContextMenu(event: MouseEvent, f: Function4Display) {
    const actions = this.getContextMenuActions() || [];
    if (actions.length === 0) return;

    event.preventDefault();
    event.stopPropagation();

    this.setSelectedFunctions([f]);
    this.contextMenuTargetFunction = f;

    const rect = this.container.nativeElement.getBoundingClientRect();
    this.contextMenuX = event.clientX - rect.left;
    this.contextMenuY = event.clientY - rect.top;
    this.contextMenuVisible = true;
  }

  public closeContextMenu() {
    this.contextMenuVisible = false;
  }

  /**
   * Executes the specific callback of a context menu action.
   */
  public handleContextMenuClick(action: FunctionAction) {
    this.closeContextMenu();
    if (action.getFunctionClick() && this.contextMenuTargetFunction) {
        action.getFunctionClick()(this.contextMenuTargetFunction);
    }
  }

  public channelHovered(channel: Channel4Display){
    if (this.getChannelMouseover()) this.getChannelMouseover()(channel);
  }

  public channelClicked(channel: Channel4Display){
    if (this.hasDragged) return;
    this.closeContextMenu();
    if (this.getChannelClick()) this.getChannelClick()(channel);
  }

  public channelMouseouted(channel: Channel4Display){
    if (this.getChannelMouseout()) this.getChannelMouseout()(channel)
  }

  private outsideClicked(){
    if (this.hasDragged) return;
    this.closeContextMenu();
    if (this.getOutsideClick()) this.getOutsideClick()();
  }

  private portClicked(p: Port4Display){
    if (this.hasDragged) return;
    this.closeContextMenu();
    if (this.getPortClick()) this.getPortClick()(p)
  }

  private portHovered(p: Port4Display){
    if (this.getPortMouseover()) this.getPortMouseover()(p);
  }

  private portMouseouted(p: Port4Display){
    if (this.getPortMouseout()) this.getPortMouseout()(p)
  }

  // --- Helper Methods ---

  /**
   * Links a new ELK edge ID to its logical CD channel.
   */
  private generateIDAndLinkToChannel(p1: Port4Elk, p2: Port4Elk) {
    let id = this.generateID();
    this.channelIdMap.set(id, this.connectionMap.get(this.portsToString(p1, p2)));
    return id;
  }

  private portsToString(p1: Port4Elk, p2: Port4Elk) {
    return `${p1.id} -> ${p2.id}`;
  }

  /**
   * Visually marks an element (thickness + color).
   */
  /**
   * State labels starting with this prefix are rendered highlighted (red, bold), e.g. to point out
   * the state a page is about. The prefix itself stays visible as a pointer.
   */
  public static readonly HIGHLIGHTED_STATE_LABEL_PREFIX = '▶ ';

  /**
   * Background of the diagram canvas; also the gap color of "double" (material) lines. Theme
   * variables (with the former fixed colors as fallback) keep text and canvas legible in light and
   * dark mode [WCA18, SC 1.4.3, 1.4.11]; a fixed light canvas in a dark theme was unreadable.
   */
  private static readonly canvasColor = 'var(--color-surface, #fdfdfd)';
  private static readonly textColor = 'var(--text-main, #333)';

  /**
   * Sets fill or stroke as a CSS property instead of an SVG presentation attribute, so that colors
   * may be CSS expressions such as var(...) or light-dark(...), which attributes do not accept.
   */
  private static paint(element: Element, property: string, value: string): void {
    (element as SVGElement).style.setProperty(property, value);
  }

  /**
   * SVG dash pattern for a border style of the Pahl & Beitz notation [PBFG07, Fig. 2.4].
   */
  private static borderDashArray(style: string): string {
    if (style === 'dashdot') {
      return '10 4 2 4';
    }
    if (style === 'dashed') {
      return '6 4';
    }
    return null;
  }

  /**
   * Draws the state labels of a function box below its name. Labels that do not fit into the box
   * are not dropped silently: the last line then reads "+k more", so the display never suggests
   * that a function has fewer states than it has. Hidden sub-functions (see maxDepthFor) are
   * announced in the last line of the box.
   */
  private drawStateLabels(group: Element, node: any, stateLabels: string[]): SVGTextElement[] {
    const svgNS = "http://www.w3.org/2000/svg";
    const texts: SVGTextElement[] = [];
    const lineHeight = 14;
    const height = node?.height ?? 180;
    const hidden: number = node?.hiddenSubFunctions ?? 0;
    const lines: string[] = [...(stateLabels ?? [])];
    const nameLabelBottomY = (node && node.labels && node.labels.length > 0)
      ? (node.labels[0].y ?? 0) + lineHeight + 4
      : lineHeight + 4;
    const available = Math.max(0, Math.floor((height - 6 - nameLabelBottomY) / lineHeight) - (hidden > 0 ? 1 : 0));
    if (lines.length > available) {
      const shown = Math.max(0, available - 1);
      const rest = lines.length - shown;
      lines.splice(shown, lines.length - shown, `+${rest} more state${rest === 1 ? '' : 's'}`);
    }
    if (hidden > 0) {
      lines.push(`▸ ${hidden} sub-function${hidden === 1 ? '' : 's'} (zoom in to see)`);
    }
    // bottom-left area of the box: in-port labels sit top-left, out-port labels bottom-right
    const firstY = Math.max(nameLabelBottomY + lineHeight - 4, height - 6 - (lines.length - 1) * lineHeight - 4);
    for (let i = 0; i < lines.length; i++) {
      const y = firstY + i * lineHeight;
      const stateText = document.createElementNS(svgNS, "text") as SVGTextElement;
      stateText.setAttribute("x", "6");
      stateText.setAttribute("y", `${y}`);
      stateText.setAttribute("font-size", "10");
      stateText.setAttribute("font-family", "Menlo, Monaco, Courier New, monospace");
      this.styleStateLabel(stateText, lines[i]);
      (stateText as SVGElement).style.cssText += "pointer-events: none;";
      stateText.textContent = lines[i];
      group.appendChild(stateText);
      texts.push(stateText);
    }
    return texts;
  }

  private styleStateLabel(text: SVGTextElement, label: string) {
    const highlighted = label != null && label.startsWith(FunctionDisplay.HIGHLIGHTED_STATE_LABEL_PREFIX);
    FunctionDisplay.paint(text, "fill", highlighted ? "light-dark(#c4004f, #ff6fa8)" : FunctionDisplay.textColor);
    text.setAttribute("font-weight", highlighted ? "bold" : "normal");
  }

  private markElement(element: Element, markedColor: string) {
    FunctionDisplay.paint(element, "stroke", markedColor);
    const baseWidth = Number(element.getAttribute('data-base-width') ?? '1');
    element.setAttribute('stroke-width', element.tagName.toLowerCase() === 'path' ? '2' : `${baseWidth + 3}`);
    if (element.tagName.toLowerCase() === 'path') {
      FunctionDisplay.paint(element, "fill", markedColor);
    }
  }

  /**
   * Resets the visual marking of an element.
   */
  private unmarkElement(element: Element, unmarkedColor: string) {
    FunctionDisplay.paint(element, "stroke", unmarkedColor);
    element.setAttribute('stroke-width', element.getAttribute('data-base-width') ?? '1');
    if (element.tagName.toLowerCase() === 'path') {
      FunctionDisplay.paint(element, "fill", unmarkedColor);
    }
  }
}
