import { Component, EventEmitter, OnInit, Output, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { UsuarioService } from '../services/usuario.service';
import { mensajeError } from '../shared';

/**
 * Activación del doble factor (TOTP, Google Authenticator) para el ciudadano.
 * Mismo flujo que en feayto:
 *  1. POST /users/activate2FA  -> beusu genera un secreto nuevo y devuelve la URL del QR.
 *  2. El ciudadano lo escanea e introduce el código de 6 dígitos.
 *  3. POST /users/verify2FACode -> beusu lo comprueba y deja el 2FA activado.
 * A partir de ahí, el login de feus pide el código (requires2FA).
 */
@Component({
  selector: 'app-dos-factores',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './dos-factores.component.html',
  styleUrl: './dos-factores.component.scss'
})
export class DosFactoresComponent implements OnInit {
  private readonly usuarioService = inject(UsuarioService);

  @Output() cerrar = new EventEmitter<void>();

  qrUrl = '';
  codigo = '';
  cargando = false;
  error = '';
  activado = false;

  ngOnInit(): void {
    this.generarQr();
  }

  generarQr(): void {
    this.cargando = true;
    this.error = '';
    this.qrUrl = '';
    this.codigo = '';
    this.usuarioService.activate2FA().subscribe({
      next: url => { this.qrUrl = url; this.cargando = false; },
      error: (e: HttpErrorResponse) => {
        this.cargando = false;
        this.error = mensajeError(e, 'No se pudo generar el código QR. Inténtalo de nuevo.');
      }
    });
  }

  confirmar(): void {
    const email = this.usuarioService.getUsuarioActual()?.email;
    const limpio = this.codigo.replace(/\s/g, '');
    if (!/^\d{6}$/.test(limpio)) {
      this.error = 'Introduce el código de 6 dígitos que muestra tu app.';
      return;
    }
    if (!email) return;
    this.cargando = true;
    this.error = '';
    this.usuarioService.verify2FACode(email, Number(limpio)).subscribe({
      next: () => { this.cargando = false; this.activado = true; },
      error: () => {
        this.cargando = false;
        this.error = 'El código no es correcto o ha caducado. Prueba con el siguiente que muestre tu app.';
      }
    });
  }
}
