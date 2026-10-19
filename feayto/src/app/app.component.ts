import { Component, OnInit, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';

import { MapaComponent } from './mapa/mapa.component';
import { CrearVehiculosComponent } from './crear-vehiculos/crear-vehiculos.component';
import { RegistroComponent } from './registro/registro.component';
import { LoginComponent } from './login/login.component';
import { UsurioService } from './services/usurio.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    MapaComponent,
    CrearVehiculosComponent,
    RegistroComponent,
    LoginComponent,
    CommonModule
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

  logout(): void {
    this.usuarioService.logout();
    this.confirmationMessage = '';
  }
}