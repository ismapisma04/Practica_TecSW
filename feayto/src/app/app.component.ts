import { Component, OnInit, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';

import { MapaComponent } from './mapa/mapa.component';
import { CrearVehiculosComponent } from './crear-vehiculos/crear-vehiculos.component';
import { RegistroComponent } from './registro/registro.component';
import { LoginComponent } from './login/login.component';
import { UsurioService } from './services/usurio.service';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    MapaComponent,
    CrearVehiculosComponent,
    RegistroComponent,
    LoginComponent,
    CommonModule,
    FormsModule
  ],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit {
  title = 'feayto';
  selectedOption = 0;

  authMode: 'login' | 'register' = 'login';
  currentUser: any = null;
  lastRegisteredEmail = '';
  confirmationMessage = '';

  public usuarioService = inject(UsurioService);

  constructor() {
    this.usuarioService.usuario$.subscribe(user => {
      this.currentUser = user;
      if (user) {
        if (this.selectedOption === 0) {
          this.selectedOption = 1; // Mostrar la primera opción al loguearse
        }
      } else {
        this.selectedOption = 0;
        this.authMode = 'login'; // Volver al formulario de login al cerrar sesión
      }
    });
  }

  ngOnInit(): void {
    if (typeof window !== 'undefined' && window.location) {
      const params = new URLSearchParams(window.location.search);
      if (params.get('confirmed') === 'true') {
        this.confirmationMessage = '¡Tu cuenta ha sido confirmada correctamente! Ya puedes iniciar sesión.';
        this.authMode = 'login';
      }
    }
  }

  setAuthMode(mode: 'login' | 'register'): void {
    this.authMode = mode;
  }

  select(option: number): void {
    this.selectedOption = option;
  }

  // Se ejecuta cuando el registro es exitoso en el backend
  onRegistroExitoso(email: string): void {
    this.lastRegisteredEmail = email;
    // No se da acceso directo a la aplicación:
    // El usuario debe ir a su correo y confirmar la cuenta antes de iniciar sesión.
  }

  // Estado para el modal de 2FA
  show2FAModal = false;
  twoFaQrUrl = '';
  twoFaInputCode = '';
  twoFaLoading = false;
  twoFaError = '';
  twoFaSuccess = '';

  logout(): void {
    this.usuarioService.logout();
    this.confirmationMessage = '';
  }

  open2FAModal(): void {
    if (!this.currentUser?.email) return;
    this.show2FAModal = true;
    this.twoFaLoading = true;
    this.twoFaError = '';
    this.twoFaSuccess = '';
    this.twoFaInputCode = '';
    this.twoFaQrUrl = '';

    this.usuarioService.activate2FA(this.currentUser.email).subscribe({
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

    this.usuarioService.verify2FACode(this.currentUser.email, codeNum).subscribe({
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