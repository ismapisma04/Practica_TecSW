import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { MapaComponent } from '../mapa/mapa.component';
import { CrearVehiculosComponent } from '../crear-vehiculos/crear-vehiculos.component';
import { UsuarioService } from '../services/usuario.service';
import { UbicarEstacionesComponent } from '../ubicar-estaciones/ubicar-estaciones.component';
import { ComprarBicisComponent } from '../comprar-bicis/comprar-bicis.component';
import { UbicarBicisComponent } from '../ubicar-bicis/ubicar-bicis.component';
import { GestionarVehiculosComponent } from '../gestionar-vehiculos/gestionar-vehiculos.component';

/** Opción del menú lateral. "icon" son los trazados SVG (atributo d) del icono. */
interface OpcionMenu {
  id: number;
  titulo: string;
  descripcion: string;
  icon: string[];
  disponible: boolean;
}

/**
 * Vista privada (/menu, protegida por authGuard): saludo "Hola, X", opciones
 * municipales, configuración de 2FA y cierre de sesión.
 */
@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [CommonModule, FormsModule, MapaComponent, CrearVehiculosComponent, UbicarEstacionesComponent,
    ComprarBicisComponent, UbicarBicisComponent, GestionarVehiculosComponent],
  templateUrl: './menu.component.html',
  styleUrl: './menu.component.scss'
})
export class MenuComponent {
  public usuarioService = inject(UsuarioService);

  selectedOption = 0;
  usuario$ = this.usuarioService.usuario$;
  mensajeBienvenida = this.usuarioService.mensajeBienvenida;
  readonly hoy = new Date();

  readonly opciones: OpcionMenu[] = [
    { id: 1, titulo: 'Crear vehículos', descripcion: 'Alta de bicicletas en el sistema', disponible: true,
      icon: ['M5.5 17.5m-3.5 0a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0', 'M18.5 17.5m-3.5 0a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0', 'M5.5 17.5 9 10h6l3.5 7.5M9 10 7.5 6.5H5M15 10l-1.5-4H16'] },
    { id: 2, titulo: 'Ubicar estaciones', descripcion: 'Municipio y puntos de recarga', disponible: true,
      icon: ['M13 2 4 14h7l-1 8 9-12h-7l1-8z'] },
    { id: 3, titulo: 'Comprar bicicletas', descripcion: 'Reserva y pago con tarjeta', disponible: true,
      icon: ['M3 3h2l2.4 12.2a2 2 0 0 0 2 1.6h8.8a2 2 0 0 0 2-1.6L22 7H6', 'M9 21m-1 0a1 1 0 1 0 2 0a1 1 0 1 0-2 0', 'M18 21m-1 0a1 1 0 1 0 2 0a1 1 0 1 0-2 0'] },
    { id: 4, titulo: 'Ubicar bicicletas', descripcion: 'Llévalas a las estaciones', disponible: true,
      icon: ['M12 22s7-6.2 7-12a7 7 0 1 0-14 0c0 5.8 7 12 7 12z', 'M9 10h6M12 7v6'] },
    { id: 5, titulo: 'Gestionar vehículos', descripcion: 'Averías, robos y bajas', disponible: true,
      icon: ['M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z'] },
    { id: 6, titulo: 'Gestionar tráfico', descripcion: 'Mapa en tiempo real', disponible: true,
      icon: ['M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2z', 'M9 4v14M15 6v14'] },
  ];

  get opcionActual(): OpcionMenu | undefined {
    return this.opciones.find(o => o.id === this.selectedOption);
  }

  // Estado del modal de 2FA
  show2FAModal = false;
  twoFaQrUrl = '';
  twoFaInputCode = '';
  twoFaLoading = false;
  twoFaError = '';
  twoFaSuccess = '';

  constructor() {
    // El saludo se muestra una sola vez, justo después del login
    this.usuarioService.mensajeBienvenida = '';
  }

  select(option: number): void {
    this.selectedOption = option;
  }

  cerrarBienvenida(): void {
    this.mensajeBienvenida = '';
  }

  iniciales(nombre?: string, apellidos?: string): string {
    return ((nombre?.[0] ?? '') + (apellidos?.[0] ?? '')).toUpperCase() || '?';
  }

  logout(): void {
    this.usuarioService.logout();
  }

  open2FAModal(): void {
    const email = this.usuarioService.getUsuarioActual()?.email;
    if (!email) return;
    this.show2FAModal = true;
    this.twoFaLoading = true;
    this.twoFaError = '';
    this.twoFaSuccess = '';
    this.twoFaInputCode = '';
    this.twoFaQrUrl = '';

    this.usuarioService.activate2FA(email).subscribe({
      next: (qrUrl: string) => {
        this.twoFaQrUrl = qrUrl;
        this.twoFaLoading = false;
      },
      error: () => {
        this.twoFaLoading = false;
        this.twoFaError = 'No se pudo generar el código QR. Comprueba que el backend esté activo.';
      }
    });
  }

  close2FAModal(): void {
    this.show2FAModal = false;
    this.twoFaError = '';
    this.twoFaSuccess = '';
    this.twoFaInputCode = '';
  }

  confirmar2FACode(): void {
    const email = this.usuarioService.getUsuarioActual()?.email;
    if (!email) return;
    if (!this.twoFaInputCode || this.twoFaInputCode.trim().length !== 6) {
      this.twoFaError = 'Por favor, introduce el código de 6 dígitos de tu app.';
      return;
    }
    const codeNum = parseInt(this.twoFaInputCode.trim(), 10);
    if (isNaN(codeNum)) {
      this.twoFaError = 'El código debe ser numérico.';
      return;
    }

    this.twoFaLoading = true;
    this.twoFaError = '';
    this.twoFaSuccess = '';

    this.usuarioService.verify2FACode(email, codeNum).subscribe({
      next: () => {
        this.twoFaLoading = false;
        this.twoFaSuccess = '¡2FA activado con éxito! Tu cuenta ya está protegida.';
      },
      error: () => {
        this.twoFaLoading = false;
        this.twoFaError = 'Código 2FA incorrecto o expirado. Revisa tu Google Authenticator.';
      }
    });
  }
}
