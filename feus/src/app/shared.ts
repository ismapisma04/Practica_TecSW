import { HttpErrorResponse } from '@angular/common/http';

/** Mensaje legible a partir del formato de error uniforme de los backends (DA-ERR-01). */
export function mensajeError(err: HttpErrorResponse, porDefecto = 'Ha ocurrido un error. Inténtalo de nuevo.'): string {
  if (err.status === 0) return 'No se puede conectar con el servidor. Comprueba que los backends estén arrancados.';
  return err.error?.message ?? porDefecto;
}

export function claseBateria(b: number | null | undefined): string {
  const v = b ?? 0;
  return v >= 60 ? 'alta' : v >= 25 ? 'media' : 'baja';
}
