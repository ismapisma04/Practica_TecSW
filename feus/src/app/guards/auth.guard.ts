import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { filter, map, take } from 'rxjs';
import { UsuarioService } from '../services/usuario.service';

/**
 * Protege /alquilar: sin sesión validada por beusu no se puede entrar escribiendo la URL.
 *
 * "Sala de espera reactiva": tras F5 la memoria está vacía y el auto-login está en
 * curso; en vez de expulsar al usuario, se espera a que beusu responda.
 */
export const authGuard: CanActivateFn = () => {
  const usuarioService = inject(UsuarioService);
  const router = inject(Router);

  // Esta aplicación es solo para ciudadanos: con otro tipo de cuenta, fuera
  const permitido = (u: { tipo?: string } | null) => !!u && u.tipo === 'CIUDADANO';

  // 1. Usuario ya en memoria reactiva: adelante si es del tipo correcto
  const actual = usuarioService.getUsuarioActual();
  if (actual) {
    if (permitido(actual)) return true;
    usuarioService.limpiarSesion();
    return router.createUrlTree(['/login']);
  }

  // 2. Hay token y el backend lo está validando (F5): esperamos su respuesta
  if (usuarioService.isCheckingSession) {
    return usuarioService.usuario$.pipe(
      filter(() => !usuarioService.isCheckingSession),
      take(1),
      map(u => {
        if (permitido(u)) return true;
        if (u) usuarioService.limpiarSesion();
        return router.createUrlTree(['/login']);
      })
    );
  }

  // 3. Sin sesión ni validación pendiente
  return router.createUrlTree(['/login']);
};
