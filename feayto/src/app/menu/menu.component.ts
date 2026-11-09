import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { MapaComponent } from '../mapa/mapa.component';
import { CrearVehiculosComponent } from '../crear-vehiculos/crear-vehiculos.component';
import { UsuarioService } from '../services/usuario.service';

/**
 * Vista privada (/menu, protegida por authGuard): saludo "Hola, X", opciones
 * municipales, configuración de 2FA y cierre de sesión.
 */
@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [CommonModule, FormsModule, MapaComponent, CrearVehiculosComponent],
  templateUrl: './menu.component.html',
  styleUrl: './menu.component.scss'
})
export class MenuComponent {
  public usuarioService = inject(UsuarioService);

  selectedOption = 0;
  usuario$ = this.usuarioService.usuario$;
  mensajeBienvenida = this.usuarioService.mensajeBienvenida;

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
