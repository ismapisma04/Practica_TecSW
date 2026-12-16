import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Bici, Estacion } from '../model/Gestion';

export interface Alquiler {
  id: number;
  /** EXCEDIDO (RN-ALQ-06): sigue en ruta, pero ha superado la duración máxima */
  estado: 'EN_CURSO' | 'EXCEDIDO' | 'DEVUELTO';
  matricula: string;
  vehiculoId: number;
  origen: string;
  destino: string;
  destinoLatitud: number;
  destinoLongitud: number;
  inicio: string;
  fin: string | null;
  bateriaInicial: number;
  bateriaFinal: number | null;
  distanciaMetros: number | null;
}

/** Punto extra 1: estaciones del municipio en el que está el ciudadano */
export interface EstacionesMunicipio {
  municipio: string | null;
  estaciones: Estacion[];
}

/** Punto extra 2: ruta caminando; puntos como [lat, lon] */
export interface RutaAPie {
  distanciaMetros: number;
  duracionSegundos: number;
  puntos: [number, number][];
}

/** Caso de uso Alquilar contra bealquileres (el token lo añade authInterceptor). */
@Injectable({ providedIn: 'root' })
export class AlquilerService {
  private http = inject(HttpClient);
  private api = `${environment.bealquileresUrl}/ciudadano`;

  cercanas(lat: number, lon: number) {
    return this.http.get<Estacion[]>(`${this.api}/estaciones`, { params: { lat, lon, max: 6 } });
  }
  estacionesDelMunicipio(lat: number, lon: number) {
    return this.http.get<EstacionesMunicipio>(`${this.api}/municipio/estaciones`, { params: { lat, lon } });
  }
  rutaAPie(estacionId: number, lat: number, lon: number) {
    return this.http.get<RutaAPie>(`${this.api}/estaciones/${estacionId}/ruta-a-pie`, { params: { lat, lon } });
  }
  disponibles(estacionId: number) { return this.http.get<Bici[]>(`${this.api}/estaciones/${estacionId}/vehiculos`); }
  destinos(estacionId: number) { return this.http.get<Estacion[]>(`${this.api}/estaciones/${estacionId}/destinos`); }
  alquilar(vehiculoId: number, destinoId: number) {
    return this.http.post<Alquiler>(`${this.api}/alquileres`, { vehiculoId, destinoId });
  }
  actual() { return this.http.get<Alquiler | null>(`${this.api}/alquileres/actual`); }
}
