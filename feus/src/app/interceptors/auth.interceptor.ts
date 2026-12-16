import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { UsuarioService } from '../services/usuario.service';

/**
 * Añade el token de sesión (cabecera estándar "Authorization: Bearer ...") a las peticiones a bealquileres,
 * que lo valida con beusu (RT-AUT-02). Si bealquileres responde 401, la sesión ya no
 * vale: se limpia y se vuelve al login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(environment.bealquileresUrl)) {
    return next(req);
  }
  const usuarioService = inject(UsuarioService);
  const token = usuarioService.getSessionToken();
  const authReq = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(authReq).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status === 401) {
        usuarioService.logout();
      }
      return throwError(() => err);
    })
  );
};
