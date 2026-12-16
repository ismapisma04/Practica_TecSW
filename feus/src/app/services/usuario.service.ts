import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, finalize, tap } from 'rxjs';
import { environment } from '../../environments/environment';

/** Registro de ciudadano: sin municipio (RN-CIU-01) */
export interface RegistroRequest {
  nombre: string;
  apellidos: string;
  email: string;
  pwd1: string;
  pwd2: string;
  /** Firma dibujada en el canvas, como data URL PNG (data:image/png;base64,...) */
  firma: string;
}

/** Respuesta de POST /users/login */
export interface LoginResponse {
  sessionToken: string | null;
  nombre: string;
  email: string;
  tipo: 'EMPLEADO' | 'CIUDADANO';
  /** La cuenta tiene 2FA: hay que repetir el login con el código */
  requires2FA: boolean;
}

/** Usuario certificado por beusu (GET /users/validateSession) */
export interface UsuarioSesion {
  email: string;
  nombre: string;
  apellidos: string;
  municipio: string;
  latitud: number;
  longitud: number;
  tipo: 'EMPLEADO' | 'CIUDADANO';
  cuotaPagada: boolean;
  fa2Activado: boolean;
}

/**
 * Estado de sesión del frontend.
 *
 * - NO se usa sessionStorage: la única fuente de verdad sobre la validez de la
 *   sesión es beusu. En el navegador solo se guarda el token (cookie).
 * - El usuario completo vive en memoria reactiva (BehaviorSubject) y solo se
 *   rellena tras validarlo contra el backend.
 * - Al arrancar (F5) se hace auto-login con el token de la cookie.
 */
/**
 * Las cookies NO distinguen puertos: localhost:4200 (feayto) y localhost:4201 (feus)
 * las compartirían. Por eso feus usa nombres propios y no hereda la sesión del empleado.
 */
const COOKIE_TOKEN = 'feusSessionToken';
const COOKIE_NOMBRE = 'feusNombre';

@Injectable({
  providedIn: 'root'
})
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly apiUrl = `${environment.beusuUrl}/users`;

  private readonly usuarioSubject = new BehaviorSubject<UsuarioSesion | null>(null);
  public readonly usuario$: Observable<UsuarioSesion | null> = this.usuarioSubject.asObservable();

  /** true mientras se valida contra beusu el token de la cookie (evita parpadeos tras F5). */
  public isCheckingSession = false;

  /** Mensaje "¡Bienvenido/a de nuevo, X!" que muestra el menú tras un login. */
  public mensajeBienvenida = '';

  constructor() {
    // Auto-login: si hay token en la cookie, se valida contra beusu
    if (this.getSessionToken()) {
      this.isCheckingSession = true;
      this.autoLogin().subscribe({
        error: () => this.limpiarSesion()
      });
    }
  }

  // ---------- Registro / cuenta ----------

  registerCiudadano(request: RegistroRequest) {
    return this.http.put(`${this.apiUrl}/registerCiudadano`, request);
  }

  /** Imagen PNG de la firma del ciudadano de la sesión (se muestra tras cada login). */
  getFirma(): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/firma`, {
      responseType: 'blob',
      headers: { Authorization: `Bearer ${this.getSessionToken() ?? ''}` }
    });
  }

  solicitarNuevaPassword(email: string) {
    return this.http.post<void>(`${this.apiUrl}/password-reset`, { email });
  }

  crearNuevaPassword(token: string, password: string, passwordConfirmation: string) {
    return this.http.post<void>(`${this.apiUrl}/password-reset/new`, { token, password, passwordConfirmation });
  }

  // ---------- Sesión ----------

  /** Login (RT-AUT-01): beusu devuelve el token, que se guarda en cookie, y se valida la sesión. */
  public login(email: string, pwd: string, code?: number): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.apiUrl}/login`, { email, password: pwd, code }).pipe(
      tap(res => {
        if (!res.sessionToken) return; // falta el código 2FA
        this.setCookie(COOKIE_TOKEN, res.sessionToken);
        this.setCookie(COOKIE_NOMBRE, res.nombre);
        this.mensajeBienvenida = `¡Bienvenido/a de nuevo, ${res.nombre}!`;
      })
    );
  }

  /** Valida el token de la cookie contra beusu y carga el usuario en memoria. */
  public autoLogin(): Observable<UsuarioSesion> {
    const token = this.getSessionToken() ?? '';
    this.isCheckingSession = true;
    return this.http
      .get<UsuarioSesion>(`${this.apiUrl}/validateSession`, { headers: { Authorization: `Bearer ${token}` } })
      .pipe(
        tap(user => this.usuarioSubject.next(user)),
        finalize(() => {
          this.isCheckingSession = false;
          // Re-emitimos para despertar al authGuard que está esperando
          this.usuarioSubject.next(this.usuarioSubject.value);
        })
      );
  }

  /** Logout seguro: beusu revoca el token, se borran cookies y memoria, y se vuelve a /login. */
  public logout(): void {
    const token = this.getSessionToken();
    const terminar = () => {
      this.limpiarSesion();
      this.router.navigate(['/login']);
    };
    if (!token) {
      terminar();
      return;
    }
    this.http.post(`${this.apiUrl}/logout`, null, { headers: { Authorization: `Bearer ${token}` } }).subscribe({
      next: terminar,
      error: terminar
    });
  }

  public limpiarSesion(): void {
    this.deleteCookie(COOKIE_TOKEN);
    this.deleteCookie(COOKIE_NOMBRE);
    this.mensajeBienvenida = '';
    this.isCheckingSession = false;
    this.usuarioSubject.next(null);
  }

  public getUsuarioActual(): UsuarioSesion | null {
    return this.usuarioSubject.value;
  }

  public getSessionToken(): string | null {
    return this.getCookie(COOKIE_TOKEN);
  }

  public getNombre(): string | null {
    return this.getUsuarioActual()?.nombre ?? this.getCookie(COOKIE_NOMBRE);
  }

  // ---------- 2FA ----------

  // beusu exige sesión en el 2FA y actúa sobre el usuario del token, no sobre el email enviado
  public activate2FA(_email?: string): Observable<string> {
    return this.http.post(`${this.apiUrl}/activate2FA`, {}, {
      responseType: 'text',
      headers: { Authorization: `Bearer ${this.getSessionToken() ?? ''}` }
    });
  }

  public verify2FACode(email: string, code: number): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/verify2FACode`, { email, code }, {
      headers: { Authorization: `Bearer ${this.getSessionToken() ?? ''}` }
    });
  }

  // ---------- Cookies ----------

  private getCookie(name: string): string | null {
    if (typeof document === 'undefined') return null;
    const pair = document.cookie.split('; ').find(c => c.startsWith(name + '='));
    if (!pair) return null;
    const value = decodeURIComponent(pair.substring(name.length + 1));
    return value || null;
  }

  private setCookie(name: string, value: string): void {
    if (typeof document === 'undefined') return;
    document.cookie = `${name}=${encodeURIComponent(value)}; path=/; SameSite=Lax`;
  }

  private deleteCookie(name: string): void {
    if (typeof document === 'undefined') return;
    document.cookie = `${name}=; path=/; Max-Age=0; SameSite=Lax`;
  }
}
