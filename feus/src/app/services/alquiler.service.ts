import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Bici, Estacion } from '../model/Gestion';

export interface Alquiler {
  id: number;
  estado: 'EN_CURSO' | 'DEVUELTO';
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

/** Caso de uso Alquilar contra bealquileres (el token lo añade authInterceptor). */
@Injectable({ providedIn: 'root' })
export class AlquilerService {
  private http = inject(HttpClient);
  private api = `${environment.bealquileresUrl}/ciudadano`;

  cercanas(lat: number, lon: number) {
    return this.http.get<Estacion[]>(`${this.api}/estaciones`, { params: { lat, lon, max: 6 } });
  }
  disponibles(estacionId: number) { return this.http.get<Bici[]>(`${this.api}/estaciones/${estacionId}/vehiculos`); }
  destinos(estacionId: number) { return this.http.get<Estacion[]>(`${this.api}/estaciones/${estacionId}/destinos`); }
  alquilar(vehiculoId: number, destinoId: number) {
    return this.http.post<Alquiler>(`${this.api}/alquileres`, { vehiculoId, destinoId });
  }
  actual() { return this.http.get<Alquiler | null>(`${this.api}/alquileres/actual`); }
}
