import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { AsyncPipe, DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { DomSanitizer, SafeUrl } from '@angular/platform-browser';
import { firstValueFrom } from 'rxjs';
import { UsuarioService } from '../services/usuario.service';
import { PagoService } from '../services/pago.service';
import { Alquiler, AlquilerService } from '../services/alquiler.service';
import { Bici, Estacion, PrepayResponse } from '../model/Gestion';
import { claseBateria, mensajeError } from '../shared';
import { MapaEstacionesComponent } from '../mapa-estaciones/mapa-estaciones.component';
import { DosFactoresComponent } from '../dos-factores/dos-factores.component';

/**
 * Pantalla principal del ciudadano (feus): cuota de alta (RN-CIU-02) y caso de uso
 * Alquilar (RN-ALQ-01, RN-ALQ-02, RT-LOC-03, RT-LOC-04). La devolución la hace el
 * simulador al llegar (Dejar); aquí solo se muestra cómo va el trayecto.
 */
@Component({
  selector: 'app-alquilar',
  standalone: true,
  imports: [FormsModule, DecimalPipe, DatePipe, AsyncPipe, MapaEstacionesComponent, DosFactoresComponent],
  templateUrl: './alquilar.component.html',
  styleUrl: './alquilar.component.scss'
})
export class AlquilarComponent implements OnInit, OnDestroy {
  usuarioService = inject(UsuarioService);
  private pagos = inject(PagoService);
  private alquileres = inject(AlquilerService);
  private sanitizer = inject(DomSanitizer);
  readonly claseBateria = claseBateria;

  usuario$ = this.usuarioService.usuario$;
  error = '';
  ok = '';

  // --- Cuota
  prepago?: PrepayResponse;
  pagando = false;
  private stripe: any;
  private card: any;

  // --- Ubicación (RT-LOC-03 / RT-LOC-04)
  localizando = false;
  posicion?: { lat: number; lon: number; origen: 'gps' | 'prueba' };
  usarPrueba = false;
  latPrueba = 38.8915;
  lonPrueba = -3.7195;

  // --- Alquiler
  estaciones: Estacion[] = [];
  estacion?: Estacion;
  bicis: Bici[] = [];
  bici?: Bici;
  destinos: Estacion[] = [];
  destino?: Estacion;
  alquilando = false;
  alquiler?: Alquiler | null;
  private sondeo?: ReturnType<typeof setInterval>;

  // --- Firma del registro (se muestra tras cada login)
  firmaUrl?: SafeUrl;
  private firmaObjectUrl?: string;

  ngOnInit(): void {
    this.cargarAlquiler();
    this.cargarFirma();
  }

  ngOnDestroy(): void {
    if (this.firmaObjectUrl) URL.revokeObjectURL(this.firmaObjectUrl);
    clearInterval(this.sondeo);
    this.card?.destroy?.();
  }

  /** GET /users/firma (beusu) -> Blob PNG -> URL local para el <img>. Si falla, no se muestra. */
  private cargarFirma(): void {
    this.usuarioService.getFirma().subscribe({
      next: blob => {
        this.firmaObjectUrl = URL.createObjectURL(blob);
        this.firmaUrl = this.sanitizer.bypassSecurityTrustUrl(this.firmaObjectUrl);
      },
      error: () => this.firmaUrl = undefined
    });
  }

  // ===================================================== Cuota de alta
  async empezarPagoCuota(): Promise<void> {
    this.pagando = true;
    this.error = '';
    try {
      this.prepago = await firstValueFrom(this.pagos.prepay('CUOTA'));
      if (!this.prepago.simulado) {
        this.stripe = await this.pagos.stripe(this.prepago.publicKey);
        setTimeout(() => {
          this.card = this.stripe.elements({ locale: 'es' }).create('card', { hidePostalCode: true });
          this.card.mount('#card-cuota');
        });
      }
    } catch (e) {
      this.error = e instanceof HttpErrorResponse ? mensajeError(e) : (e as Error).message;
    } finally {
      this.pagando = false;
    }
  }

  async pagarCuota(): Promise<void> {
    if (!this.prepago) return;
    this.pagando = true;
    this.error = '';
    try {
      if (!this.prepago.simulado) {
        const r = await this.stripe.confirmCardPayment(this.prepago.clientSecret, { payment_method: { card: this.card } });
        if (r.error) throw new Error(r.error.message ?? 'El pago no se ha podido completar');
      }
      await firstValueFrom(this.pagos.confirm(this.prepago.pagoId));
      await firstValueFrom(this.usuarioService.autoLogin()); // refresca cuotaPagada
      this.prepago = undefined;
      this.ok = '¡Cuenta activada! Ya puedes alquilar bicicletas.';
    } catch (e) {
      this.error = e instanceof HttpErrorResponse ? mensajeError(e) : (e as Error).message;
    } finally {
      this.pagando = false;
    }
  }

  // ===================================================== Ubicación
  /** RT-LOC-03: API Geolocation del navegador */
  localizar(): void {
    this.error = '';
    if (!navigator.geolocation) {
      this.error = 'Tu navegador no permite obtener la ubicación. Usa coordenadas de prueba.';
      this.usarPrueba = true;
      return;
    }
    this.localizando = true;
    navigator.geolocation.getCurrentPosition(
      pos => {
        this.localizando = false;
        this.fijarPosicion(pos.coords.latitude, pos.coords.longitude, 'gps');
      },
      () => {
        this.localizando = false;
        this.usarPrueba = true;
        this.error = 'No se ha podido obtener tu ubicación. Revisa los permisos o usa coordenadas de prueba.';
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  }

  /** RT-LOC-04: sustituir la posición por coordenadas de prueba */
  usarCoordenadasPrueba(): void {
    if (Math.abs(this.latPrueba) > 90 || Math.abs(this.lonPrueba) > 180) {
      this.error = 'Coordenadas no válidas';
      return;
    }
    this.error = '';
    this.fijarPosicion(this.latPrueba, this.lonPrueba, 'prueba');
  }

  private fijarPosicion(lat: number, lon: number, origen: 'gps' | 'prueba'): void {
    this.posicion = { lat, lon, origen };
    this.estacion = undefined;
    this.bici = undefined;
    this.destino = undefined;
    this.alquileres.cercanas(lat, lon).subscribe({
      next: e => {
        this.estaciones = e;
        // Paso 2: la estación en la que se encuentra = la más cercana
        if (e.length) this.elegirEstacion(e[0]);
      },
      error: (err: HttpErrorResponse) => this.error = mensajeError(err)
    });
  }

  // ===================================================== Alquilar
  elegirEstacion(e: Estacion): void {
    this.estacion = e;
    this.bici = undefined;
    this.destino = undefined;
    this.bicis = [];
    this.destinos = [];
    this.alquileres.disponibles(e.id).subscribe({ next: b => this.bicis = b, error: err => this.error = mensajeError(err) });
    this.alquileres.destinos(e.id).subscribe({ next: d => this.destinos = d, error: err => this.error = mensajeError(err) });
  }

  alquilar(): void {
    if (!this.bici || !this.destino) return;
    this.alquilando = true;
    this.error = '';
    this.alquileres.alquilar(this.bici.id, this.destino.id).subscribe({
      next: a => {
        this.alquilando = false;
        this.alquiler = a;
        this.ok = `¡Listo! Ya puedes usar la bicicleta ${a.matricula}.`;
        this.vigilar();
      },
      error: (err: HttpErrorResponse) => {
        this.alquilando = false;
        this.error = mensajeError(err);
        if (this.estacion) this.elegirEstacion(this.estacion); // la lista puede haber cambiado
      }
    });
  }

  private cargarAlquiler(): void {
    this.alquileres.actual().subscribe({
      next: a => {
        // Un trayecto ya terminado en otra sesión no se muestra: se empieza uno nuevo.
        // El resumen "Bicicleta devuelta" solo aparece al acabar el que se está siguiendo.
        const abierto = a?.estado === 'EN_CURSO' || a?.estado === 'EXCEDIDO';
        this.alquiler = abierto ? a : null;
        if (abierto) this.vigilar();
      },
      error: () => this.alquiler = null
    });
  }

  /** Mientras la bici va de camino se consulta cada 3 s si el simulador ya la ha dejado */
  private vigilar(): void {
    clearInterval(this.sondeo);
    this.sondeo = setInterval(() => {
      this.alquileres.actual().subscribe(a => {
        this.alquiler = a;
        if (a?.estado === 'DEVUELTO') {
          clearInterval(this.sondeo);
          this.ok = '';
        }
      });
    }, 3000);
  }

  nuevoAlquiler(): void {
    this.alquiler = null;
    this.ok = '';
    if (this.posicion) this.fijarPosicion(this.posicion.lat, this.posicion.lon, this.posicion.origen);
  }

  get enCurso(): boolean {
    return this.alquiler?.estado === 'EN_CURSO' || this.alquiler?.estado === 'EXCEDIDO';
  }

  /** RN-ALQ-04: las bicis con poca batería se ven, pero no se pueden elegir */
  elegirBici(b: Bici): void {
    if (b.alquilable === false) return;
    this.bici = b;
  }

  /** Modal para activar el doble factor (criterio "Doble factor" también para ciudadanos) */
  mostrar2FA = false;

  logout(): void {
    this.usuarioService.logout();
  }
}
