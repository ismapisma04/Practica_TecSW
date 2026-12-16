export interface MunicipioInfo {
  municipio: string;
  cargado: boolean;
  puntosDeInteres: number;
  latitud: number | null;
  longitud: number | null;
}

export interface PuntoInteres {
  id: string;
  nombre: string;
  latitud: number;
  longitud: number;
  ocupado: boolean;
}

export interface Estacion {
  id: number;
  nombre: string;
  municipio: string;
  latitud: number;
  longitud: number;
  capacidad: number;
  aparcadas: number;
  enCamino: number;
  disponibles: number;
  distanciaMetros: number | null;
}

export interface Bici {
  id: number;
  matricula: string;
  latitudActual: number | null;
  longitudActual: number | null;
  distanciaTotal: number;
  bateria: number;
  activo: boolean;
  municipio: string | null;
  estacionId: number | null;
  estacion: string | null;
  preasignada: boolean;
  alquilada: boolean;
  observacion: string | null;
  /** RN-ALQ-04: false si la batería está por debajo del mínimo para alquilar */
  alquilable?: boolean | null;
}

export interface Precio {
  precioEuros: number;
  minutosPreasignacion: number;
  libres: number;
}

export interface Compra {
  id: string;
  municipio: string;
  cantidad: number;
  importeCentimos: number;
  estado: string;
  expira: string;
}

export interface PrepayResponse {
  pagoId: string;
  clientSecret: string;
  importeCentimos: number;
  publicKey: string;
  simulado: boolean;
}

export interface PaymentsConfig {
  publicKey: string;
  simulado: boolean;
  cuotaCentimos: number;
}
