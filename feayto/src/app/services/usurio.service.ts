import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface RegistroRequest {
  nombre: string;
  apellidos: string;
  email: string;
  municipio: string;
  latitud: number;
  longitud: number;
  pwd1: string;
  pwd2: string;
}

@Injectable({
  providedIn: 'root'
})
export class UsurioService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.beusuUrl}/users`;

  private readonly usuarioSubject = new BehaviorSubject<any>(
    (() => {
      try {
        const stored = typeof sessionStorage !== 'undefined' ? sessionStorage.getItem('usuarioLogueado') : null;
        return stored ? JSON.parse(stored) : null;
      } catch {
        return null;
      }
    })()
  );
  public readonly usuario$: Observable<any> = this.usuarioSubject.asObservable();

  registerMunicipio(request: RegistroRequest) {
    return this.http.put(`${this.apiUrl}/registerMunicipio`, request);
  }

  public login(email: string, pwd: string): Observable<string> {
    return this.http.post(`${this.apiUrl}/login`, { email, password: pwd }, { responseType: 'text' });
  }

  public activate2FA(email: string): Observable<string> {
    return this.http.post(`${this.apiUrl}/activate2FA?email=${encodeURIComponent(email)}`, {}, { responseType: 'text' });
  }

  public verify2FACode(email: string, code: number): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/verify2FACode`, { email, code });
  }

  public setUsuario(user: any): void {
    if (typeof sessionStorage !== 'undefined') {
      if (user) {
        sessionStorage.setItem('usuarioLogueado', JSON.stringify(user));
      } else {
        sessionStorage.removeItem('usuarioLogueado');
      }
    }
    this.usuarioSubject.next(user);
  }

  public logout(): void {
    this.setUsuario(null);
  }
}
