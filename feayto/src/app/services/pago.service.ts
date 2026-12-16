import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { PaymentsConfig, PrepayResponse } from '../model/Gestion';
import { UsuarioService } from './usuario.service';

/**
 * PaymentsController de beusu (anexo 11.3): prepay -> el navegador cobra la tarjeta
 * directamente contra Stripe -> confirm. beusu comprueba con Stripe que el cobro
 * se hizo de verdad antes de asignar las bicicletas (sin webhook).
 */
@Injectable({ providedIn: 'root' })
export class PagoService {
  private http = inject(HttpClient);
  private usuario = inject(UsuarioService);
  private api = `${environment.beusuUrl}/payments`;
  private stripePromise?: Promise<any>;

  private headers() {
    return { Authorization: `Bearer ${this.usuario.getSessionToken() ?? ''}` };
  }

  config() { return this.http.get<PaymentsConfig>(`${this.api}/config`); }

  prepay(concepto: 'COMPRA_BICIS' | 'CUOTA', compraId?: string) {
    return this.http.post<PrepayResponse>(`${this.api}/prepay`, { concepto, compraId }, { headers: this.headers() });
  }

  confirm(pagoId: string) {
    return this.http.post<{ pagoId: string; estado: string; mensaje: string }>(
      `${this.api}/confirm`, { pagoId }, { headers: this.headers() });
  }

  /** Carga Stripe.js (solo hace falta en modo real) */
  stripe(publicKey: string): Promise<any> {
    if (!this.stripePromise) {
      this.stripePromise = new Promise((resolve, reject) => {
        if ((window as any).Stripe) return resolve((window as any).Stripe(publicKey));
        const s = document.createElement('script');
        s.src = 'https://js.stripe.com/v3/';
        s.onload = () => resolve((window as any).Stripe(publicKey));
        s.onerror = () => { this.stripePromise = undefined; reject(new Error('No se ha podido cargar Stripe')); };
        document.head.appendChild(s);
      });
    }
    return this.stripePromise;
  }
}
