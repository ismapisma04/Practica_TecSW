import { AfterViewInit, Component, ElementRef, EventEmitter, HostListener, OnDestroy, Output, ViewChild } from '@angular/core';

/**
 * Canvas para que el ciudadano firme al registrarse.
 *
 * - Usa Pointer Events: funciona igual con ratón, dedo o lápiz (interfaz responsive).
 * - El canvas se dimensiona a su ancho real en pantalla y al devicePixelRatio, para
 *   que el trazo sea nítido en móvil y no se deforme.
 * - Cada vez que se termina un trazo emite la firma como data URL PNG; al borrar emite null.
 */
@Component({
  selector: 'app-firma-pad',
  standalone: true,
  templateUrl: './firma-pad.component.html',
  styleUrl: './firma-pad.component.scss'
})
export class FirmaPadComponent implements AfterViewInit, OnDestroy {
  @ViewChild('canvas', { static: true }) private canvasRef!: ElementRef<HTMLCanvasElement>;
  @Output() readonly firmaChange = new EventEmitter<string | null>();

  vacia = true;
  private ctx!: CanvasRenderingContext2D;
  private dibujando = false;
  private resizeObserver?: ResizeObserver;

  ngAfterViewInit(): void {
    this.ctx = this.canvasRef.nativeElement.getContext('2d')!;
    this.ajustarTamano();
    // Si cambia el ancho (giro del móvil, ventana) se reajusta; el canvas se borra al redimensionar
    if (typeof ResizeObserver !== 'undefined') {
      let anchoPrevio = this.canvasRef.nativeElement.clientWidth;
      this.resizeObserver = new ResizeObserver(() => {
        const ancho = this.canvasRef.nativeElement.clientWidth;
        if (ancho !== anchoPrevio) {
          anchoPrevio = ancho;
          this.limpiar();
        }
      });
      this.resizeObserver.observe(this.canvasRef.nativeElement);
    }
  }

  ngOnDestroy(): void {
    this.resizeObserver?.disconnect();
  }

  onPointerDown(e: PointerEvent): void {
    e.preventDefault();
    this.canvasRef.nativeElement.setPointerCapture(e.pointerId);
    this.dibujando = true;
    const { x, y } = this.punto(e);
    this.ctx.beginPath();
    this.ctx.moveTo(x, y);
    // Un toque sin mover también deja un punto
    this.ctx.lineTo(x + 0.1, y + 0.1);
    this.ctx.stroke();
  }

  onPointerMove(e: PointerEvent): void {
    if (!this.dibujando) return;
    e.preventDefault();
    const { x, y } = this.punto(e);
    this.ctx.lineTo(x, y);
    this.ctx.stroke();
  }

  @HostListener('window:pointerup')
  onPointerUp(): void {
    if (!this.dibujando) return;
    this.dibujando = false;
    this.vacia = false;
    this.firmaChange.emit(this.exportar());
  }

  limpiar(): void {
    this.ajustarTamano();
    this.vacia = true;
    this.firmaChange.emit(null);
  }

  /** PNG con fondo blanco (si no, el fondo transparente se vería negro en algunos visores). */
  private exportar(): string {
    const origen = this.canvasRef.nativeElement;
    const copia = document.createElement('canvas');
    copia.width = origen.width;
    copia.height = origen.height;
    const c = copia.getContext('2d')!;
    c.fillStyle = '#ffffff';
    c.fillRect(0, 0, copia.width, copia.height);
    c.drawImage(origen, 0, 0);
    return copia.toDataURL('image/png');
  }

  private ajustarTamano(): void {
    const canvas = this.canvasRef.nativeElement;
    const ratio = Math.max(window.devicePixelRatio || 1, 1);
    canvas.width = Math.round(canvas.clientWidth * ratio);
    canvas.height = Math.round(canvas.clientHeight * ratio);
    this.ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    this.ctx.lineWidth = 2.2;
    this.ctx.lineCap = 'round';
    this.ctx.lineJoin = 'round';
    this.ctx.strokeStyle = '#0f172a';
  }

  private punto(e: PointerEvent): { x: number; y: number } {
    const r = this.canvasRef.nativeElement.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  }
}
