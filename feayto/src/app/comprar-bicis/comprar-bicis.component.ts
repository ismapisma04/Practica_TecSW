import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { GestionService } from '../services/gestion.service';
import { PagoService } from '../services/pago.service';
import { Compra, Precio, PrepayResponse } from '../model/Gestion';
import { mensajeError } from '../shared';

type Paso = 'eleccion' | 'pago' | 'hecho';

/**
 * Comprar bicicletas: escenario normal del anexo 11.3.
 * 1.1 precio -> 2.1 prerreservar -> 2.3 prepay -> 4.1 cobro en Stripe -> 4.3 confirm.
 */
@Component({
  selector: 'app-comprar-bicis',
  standalone: true,
  imports: [FormsModule, CurrencyPipe],
  templateUrl: './comprar-bicis.component.html'
})
export class ComprarBicisComponent implements OnInit, OnDestroy {
  private gestion = inject(GestionService);
  private pagos = inject(PagoService);

  paso: Paso = 'eleccion';
  precio?: Precio;
  cantidad = 1;
  compra?: Compra;
  prepago?: PrepayResponse;
  procesando = false;
  error = '';
  restante = '';

  private stripe: any;
  private card: any;
  private reloj?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    this.gestion.precio().subscribe({
      next: p => this.precio = p,
      error: (e: HttpErrorResponse) => this.error = mensajeError(e)
    });
  }

  ngOnDestroy(): void {
    clearInterval(this.reloj);
    this.card?.destroy?.();
  }

  get total(): number {
    return (this.precio?.precioEuros ?? 0) * (this.cantidad || 0);
  }

  cambiar(delta: number): void {
    const max = Math.max(1, this.precio?.libres ?? 1);
    this.cantidad = Math.min(max, Math.max(1, (this.cantidad || 1) + delta));
  }

  /** Paso 2 del anexo: preasignación + solicitud de prepago */
  async irAlPago(): Promise<void> {
    this.procesando = true;
    this.error = '';
    try {
      this.compra = await firstValueFrom(this.gestion.prerreservar(this.cantidad));
      this.prepago = await firstValueFrom(this.pagos.prepay('COMPRA_BICIS', this.compra.id));
      this.paso = 'pago';
      this.iniciarReloj();
      if (!this.prepago.simulado) {
        this.stripe = await this.pagos.stripe(this.prepago.publicKey);
        setTimeout(() => {
          this.card = this.stripe.elements({ locale: 'es' }).create('card', {
            hidePostalCode: true,
            style: { base: { fontSize: '16px', color: '#0f172a', fontFamily: 'Plus Jakarta Sans, sans-serif' } }
          });
          this.card.mount('#card-element');
        });
      }
    } catch (e) {
      this.error = e instanceof HttpErrorResponse ? mensajeError(e) : (e as Error).message;
    } finally {
      this.procesando = false;
    }
  }

  /** Pasos 4.1 (cobro directo contra Stripe) y 4.3 (beusu verifica y asigna) */
  async pagar(): Promise<void> {
    if (!this.prepago) return;
    this.procesando = true;
    this.error = '';
    try {
      if (!this.prepago.simulado) {
        const r = await this.stripe.confirmCardPayment(this.prepago.clientSecret, { payment_method: { card: this.card } });
        if (r.error) throw new Error(r.error.message ?? 'El pago no se ha podido completar');
      }
      await firstValueFrom(this.pagos.confirm(this.prepago.pagoId));
      this.paso = 'hecho';
      clearInterval(this.reloj);
    } catch (e) {
      this.error = e instanceof HttpErrorResponse ? mensajeError(e) : (e as Error).message;
    } finally {
      this.procesando = false;
    }
  }

  nueva(): void {
    this.card?.destroy?.();
    this.card = undefined;
    this.paso = 'eleccion';
    this.compra = undefined;
    this.prepago = undefined;
    this.cantidad = 1;
    this.error = '';
    clearInterval(this.reloj);
    this.ngOnInit();
  }

  private iniciarReloj(): void {
    const fin = new Date(this.compra!.expira).getTime();
    const tick = () => {
      const s = Math.max(0, Math.floor((fin - Date.now()) / 1000));
      this.restante = `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
      if (s === 0) {
        clearInterval(this.reloj);
        this.error = 'La reserva ha caducado. Vuelve a empezar la compra.';
      }
    };
    tick();
    this.reloj = setInterval(tick, 1000);
  }
}
