import { AfterViewInit, Component, OnDestroy, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import * as L from 'leaflet';
import { SimuladorService } from '../services/simulador.service';
import { UsuarioService } from '../services/usuario.service';
import { VehiculoDto } from '../model/VehiculoDto';
import { Bici, Estacion } from '../model/Gestion';
import { environment } from '../../environments/environment';

/** Lo que bealquileres envía por el WebSocket cada 2 s */
interface FotoMapa {
  municipio: string;
  cargado: boolean;
  latitud?: number;
  longitud?: number;
  estaciones: Estacion[];
  aparcadas: Bici[];
  enCirculacion: (VehiculoDto & { alquilerId?: number | null })[];
  simuladorDisponible: boolean;
}

/**
 * Consultar mapa (RT-LOC-01 OpenStreetMap, RT-LOC-02 WebSocket con bealquileres).
 * El municipio lo decide bealquileres a partir del token (sección 9.1).
 */
@Component({
  selector: 'app-mapa',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './mapa.component.html',
  styleUrl: './mapa.component.scss'
})
export class MapaComponent implements AfterViewInit, OnDestroy {
  private simulador = inject(SimuladorService);
  private usuario = inject(UsuarioService);

  estado: 'conectando' | 'conectado' | 'reconectando' = 'conectando';
  foto?: FotoMapa;
  vehiculos: FotoMapa['enCirculacion'] = [];
  mensaje = '';

  private map!: L.Map;
  private ws?: WebSocket;
  private cerrando = false;
  private espera = 1000;
  private centrado = false;
  private capaEstaciones = L.layerGroup();
  private markers = new Map<string, L.Marker>();
  private rutaSeleccionada?: L.Polyline;

  ngAfterViewInit(): void {
    this.map = L.map('map').setView([40.0, -3.7], 6);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(this.map);
    this.capaEstaciones.addTo(this.map);
    this.conectar();
  }

  private conectar(): void {
    const token = this.usuario.getSessionToken() ?? '';
    this.ws = new WebSocket(`${environment.bealquileresWsUrl}?sessionToken=${encodeURIComponent(token)}`);
    this.ws.onopen = () => { this.estado = 'conectado'; this.espera = 1000; };
    this.ws.onmessage = ev => this.aplicar(JSON.parse(ev.data));
    this.ws.onclose = () => {
      if (this.cerrando) return;
      // Reconexión con espera creciente (RC-DISP-02): bealquileres puede haberse reiniciado
      this.estado = 'reconectando';
      setTimeout(() => this.conectar(), this.espera);
      this.espera = Math.min(this.espera * 2, 15000);
    };
  }

  private aplicar(f: FotoMapa): void {
    this.foto = f;
    this.vehiculos = f.enCirculacion;
    if (!this.centrado && f.latitud != null && f.longitud != null) {
      this.map.setView([f.latitud, f.longitud], 15);
      this.centrado = true;
      setTimeout(() => this.map.invalidateSize());
    }
    this.pintarEstaciones(f);
    this.actualizarMarcadores();
  }

  private pintarEstaciones(f: FotoMapa): void {
    this.capaEstaciones.clearLayers();
    for (const e of f.estaciones) {
      const llena = e.aparcadas + e.enCamino >= e.capacidad;
      L.marker([e.latitud, e.longitud], {
        icon: L.divIcon({
          className: 'station-marker',
          html: `<div class="st ${llena ? 'full' : ''}"><b>${e.disponibles}</b><small>/${e.capacidad}</small></div>`,
          iconSize: [46, 30],
          iconAnchor: [23, 15]
        }),
        zIndexOffset: -100
      }).bindTooltip(`<strong>${e.nombre}</strong><br>${e.disponibles} disponibles · ${e.aparcadas} aparcadas · ${e.enCamino} llegando`)
        .addTo(this.capaEstaciones);
    }
  }

  private icono(v: FotoMapa['enCirculacion'][number]): L.DivIcon {
    const alquilada = v.alquilerId != null;
    return L.divIcon({
      className: 'bicycle-marker',
      html: `<div class="bicycle-marker-content ${alquilada ? 'rented' : ''}">
               <div class="bicycle-icon">🚲</div>
               <div class="bicycle-label">${v.matricula}</div>
             </div>`,
      iconSize: [60, 48],
      iconAnchor: [30, 20]
    });
  }

  private actualizarMarcadores(): void {
    const actuales = new Set<string>();
    for (const v of this.vehiculos) {
      actuales.add(v.matricula);
      const m = this.markers.get(v.matricula);
      if (m) {
        m.setLatLng([v.latitudActual, v.longitudActual]);
      } else {
        const nuevo = L.marker([v.latitudActual, v.longitudActual], { icon: this.icono(v) })
          .bindTooltip(v.alquilerId != null ? `Alquilada · ${v.matricula}` : v.matricula)
          .addTo(this.map);
        this.markers.set(v.matricula, nuevo);
      }
    }
    for (const [matricula, marker] of this.markers) {
      if (!actuales.has(matricula)) {
        marker.remove();
        this.markers.delete(matricula);
      }
    }
  }

  mostrarRuta(v: VehiculoDto): void {
    if (!this.foto) return;
    this.simulador.getRuta(this.foto.municipio, v.matricula).subscribe(puntos => {
      this.rutaSeleccionada?.remove();
      this.rutaSeleccionada = L.polyline(puntos.map(p => [p.latitude, p.longitude] as L.LatLngExpression),
        { weight: 5, opacity: 0.85, color: '#0d9488' }).addTo(this.map);
    });
  }

  generarBicicleta(): void {
    if (!this.foto) return;
    this.simulador.generateBicycle(this.foto.municipio).subscribe({
      next: r => this.mensaje = r.elements?.[0]?.arrancado ? 'Bicicleta generada.' : (r.response ?? r.elements?.[0]?.error ?? ''),
      error: () => this.mensaje = 'El simulador no está disponible.'
    });
  }

  simulacionAleatoria(): void {
    if (!this.foto) return;
    this.simulador.simulacionAleatoria(this.foto.municipio).subscribe({
      next: () => this.mensaje = 'Simulación aleatoria en marcha.',
      error: () => this.mensaje = 'El simulador no está disponible.'
    });
  }

  get alquiladas(): number {
    return this.vehiculos.filter(v => v.alquilerId != null).length;
  }

  ngOnDestroy(): void {
    this.cerrando = true;
    this.ws?.close();
    this.map?.remove();
  }
}
