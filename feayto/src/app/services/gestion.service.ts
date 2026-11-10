import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Bici, Compra, Estacion, MunicipioInfo, Precio, PuntoInteres } from '../model/Gestion';

/**
 * Casos de uso del empleado sobre bealquileres. El token lo añade authInterceptor
 * y el municipio NUNCA se envía: bealquileres lo obtiene de beusu (sección 9.1).
 */
@Injectable({ providedIn: 'root' })
export class GestionService {
  private http = inject(HttpClient);
  private api = environment.bealquileresUrl;

  // Especificar municipio
  municipio() { return this.http.get<MunicipioInfo>(`${this.api}/municipios/mio`); }
  cargarMunicipio(limit?: number) {
    const q = limit ? `?limit=${limit}` : '';
    return this.http.post<{ municipio: string; puntosDeInteres: number }>(`${this.api}/municipios/load${q}`, null);
  }

  // Ubicar estación
  estaciones() { return this.http.get<Estacion[]>(`${this.api}/estaciones`); }
  puntos(q: string, limite = 60) {
    return this.http.get<PuntoInteres[]>(`${this.api}/estaciones/puntos`, { params: { q, limite } });
  }
  crearEstacion(featureId: string, capacidad: number, nombre?: string) {
    return this.http.post<Estacion>(`${this.api}/estaciones`, { featureId, capacidad, nombre });
  }

  // Ubicar bicicletas / Gestionar bicicleta
  misBicis() { return this.http.get<Bici[]>(`${this.api}/vehiculos/mios`); }
  ubicar(estacionId: number, vehiculoIds: number[]) {
    return this.http.post<Estacion>(`${this.api}/estaciones/${estacionId}/vehiculos`, { vehiculoIds });
  }
  cambiarEstado(id: number, activo: boolean, observacion: string) {
    return this.http.put<Bici>(`${this.api}/vehiculos/${id}/estado`, { activo, observacion });
  }

  // Comprar bicicletas (anexo 11.3, mensajes 1.1 y 2.1)
  precio() { return this.http.get<Precio>(`${this.api}/vehiculos/precio`); }
  prerreservar(cantidad: number) { return this.http.post<Compra>(`${this.api}/vehiculos/prerreservar`, { cantidad }); }
}
