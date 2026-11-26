import {
  AfterViewInit, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output,
  SimpleChanges, ViewChild, ViewEncapsulation, inject
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription } from 'rxjs';
import * as L from 'leaflet';
import { AlquilerService, RutaAPie } from '../services/alquiler.service';
import { Estacion } from '../model/Gestion';
import { mensajeError } from '../shared';

/**
 * Puntos extra de feus:
 *  1. Consultar en un mapa (OpenStreetMap) las estaciones del municipio en el que está
 *     el ciudadano, a partir de su posición: la de la API Geolocation o la de prueba
 *     (mismo mecanismo que el caso de uso Alquilar, RT-LOC-03 / RT-LOC-04).
 *  2. Marcar la ruta CAMINANDO desde esa posición hasta la estación elegida.
 *
 * Pulsar una estación del mapa la elige también para el alquiler (evento "elegir").
 */
@Component({
  selector: 'app-mapa-estaciones',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './mapa-estaciones.component.html',
  styleUrl: './mapa-estaciones.component.scss',
  // Los marcadores los crea Leaflet fuera de Angular: sin encapsulación para poder darles estilo
  encapsulation: ViewEncapsulation.None
})
export class MapaEstacionesComponent implements AfterViewInit, OnChanges, OnDestroy {
  private alquileres = inject(AlquilerService);

  /** Posición del ciudadano (real o de prueba) */
  @Input({ required: true }) posicion!: { lat: number; lon: number };
  /** Estación elegida en el paso 2 de Alquilar */
  @Input() seleccionada?: Estacion;
  @Output() elegir = new EventEmitter<Estacion>();

  @ViewChild('mapa') private contenedor!: ElementRef<HTMLDivElement>;

  municipio: string | null = null;
  estaciones: Estacion[] = [];
  ruta?: RutaAPie;
  cargandoRuta = false;
  error = '';

  private map?: L.Map;
  private capaEstaciones = L.layerGroup();
  private marcadorUsuario?: L.Marker;
  private lineaRuta?: L.Polyline;
  private peticionRuta?: Subscription;

  ngAfterViewInit(): void {
    this.map = L.map(this.contenedor.nativeElement, { scrollWheelZoom: false })
      .setView([this.posicion.lat, this.posicion.lon], 15);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(this.map);
    this.capaEstaciones.addTo(this.map);
    this.cargarEstaciones();
  }

  ngOnChanges(cambios: SimpleChanges): void {
    if (!this.map) return; // la primera vez lo hace ngAfterViewInit
    if (cambios['posicion']) {
      this.cargarEstaciones();
    } else if (cambios['seleccionada']) {
      this.pintarEstaciones();
      this.calcularRuta();
    }
  }

  ngOnDestroy(): void {
    this.peticionRuta?.unsubscribe();
    this.map?.remove();
  }

  /** Extra 1: estaciones del municipio en el que está el ciudadano */
  private cargarEstaciones(): void {
    this.error = '';
    this.pintarUsuario();
    this.alquileres.estacionesDelMunicipio(this.posicion.lat, this.posicion.lon).subscribe({
      next: r => {
        this.municipio = r.municipio;
        this.estaciones = r.estaciones;
        this.pintarEstaciones();
        this.encuadrar();
        this.calcularRuta();
      },
      error: (e: HttpErrorResponse) => this.error = mensajeError(e)
    });
  }

  /** Extra 2: ruta a pie desde la posición hasta la estación elegida */
  private calcularRuta(): void {
    this.peticionRuta?.unsubscribe();
    this.lineaRuta?.remove();
    this.lineaRuta = undefined;
    this.ruta = undefined;
    const destino = this.seleccionada;
    if (!destino) return;
    this.cargandoRuta = true;
    this.error = '';
    this.peticionRuta = this.alquileres.rutaAPie(destino.id, this.posicion.lat, this.posicion.lon).subscribe({
      next: r => {
        this.cargandoRuta = false;
        this.ruta = r;
        this.lineaRuta = L.polyline(r.puntos, {
          color: '#0f766e', weight: 5, opacity: .9, dashArray: '2 9', lineCap: 'round'
        }).addTo(this.map!);
        this.map!.fitBounds(this.lineaRuta.getBounds().extend([this.posicion.lat, this.posicion.lon]),
          { padding: [40, 40], maxZoom: 17 });
      },
      error: (e: HttpErrorResponse) => {
        // Si falla el servicio de rutas, el mapa y el alquiler siguen funcionando (RC-DISP-01)
        this.cargandoRuta = false;
        this.error = mensajeError(e, 'No se ha podido calcular la ruta a pie.');
      }
    });
  }

  private pintarUsuario(): void {
    const pos: L.LatLngExpression = [this.posicion.lat, this.posicion.lon];
    if (this.marcadorUsuario) {
      this.marcadorUsuario.setLatLng(pos);
      return;
    }
    this.marcadorUsuario = L.marker(pos, {
      icon: L.divIcon({ className: 'me-user', html: '<span></span>', iconSize: [22, 22], iconAnchor: [11, 11] }),
      zIndexOffset: 1000,
      title: 'Estás aquí'
    }).bindTooltip('Estás aquí').addTo(this.map!);
  }

  private pintarEstaciones(): void {
    this.capaEstaciones.clearLayers();
    for (const e of this.estaciones) {
      const elegida = e.id === this.seleccionada?.id;
      const clase = elegida ? 'elegida' : e.disponibles > 0 ? 'con-bicis' : 'sin-bicis';
      L.marker([e.latitud, e.longitud], {
        icon: L.divIcon({
          className: `me-station ${clase}`,
          html: `<span>${e.disponibles}</span>`,
          iconSize: [34, 34],
          iconAnchor: [17, 17]
        }),
        title: e.nombre,
        zIndexOffset: elegida ? 500 : 0
      })
        .bindTooltip(`<strong>${escapar(e.nombre)}</strong><br>${e.disponibles} de ${e.capacidad} bicis disponibles`)
        .on('click', () => this.elegir.emit(e))
        .addTo(this.capaEstaciones);
    }
  }

  private encuadrar(): void {
    const puntos: L.LatLngTuple[] = this.estaciones.map(e => [e.latitud, e.longitud]);
    puntos.push([this.posicion.lat, this.posicion.lon]);
    if (puntos.length > 1) this.map!.fitBounds(L.latLngBounds(puntos), { padding: [40, 40], maxZoom: 16 });
    else this.map!.setView(puntos[0], 15);
  }

  /** Minutos andando, redondeados hacia arriba */
  get minutos(): number {
    return Math.max(1, Math.ceil((this.ruta?.duracionSegundos ?? 0) / 60));
  }
}

/** El nombre de la estación viene de idee.es: se escapa antes de meterlo en el HTML del tooltip */
function escapar(texto: string): string {
  return texto.replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]!));
}
