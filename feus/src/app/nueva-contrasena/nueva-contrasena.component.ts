import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';

/**
 * Casos de uso "Solicitar nueva contraseña" y "Crear nueva contraseña".
 * - Sin token en la URL: se pide el email (mensaje siempre neutro, RC-SEC-03).
 * - Con ?token=... (enlace del correo): se piden la nueva contraseña y su confirmación.
 */
@Component({
  selector: 'app-nueva-contrasena',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './nueva-contrasena.component.html',
  styleUrl: '../login/login.component.scss'
})
export class NuevaContrasenaComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsuarioService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  private readonly passwordPattern = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

  token: string | null = null;
  mensaje = '';
  errorMessage = '';
  isSubmitting = false;

  solicitudForm = this.fb.group({
    email: ['', [Validators.required, Validators.email]]
  });

  nuevaForm = this.fb.group({
    password: ['', [Validators.required, Validators.pattern(this.passwordPattern)]],
    passwordConfirmation: ['', Validators.required]
  }, { validators: (c: AbstractControl): ValidationErrors | null =>
      c.get('password')?.value === c.get('passwordConfirmation')?.value ? null : { passwordMismatch: true } });

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParamMap.get('token');
    // beusu redirige con ?invalid=true si el enlace caducó o no existe (sin decir cuál)
    if (this.route.snapshot.queryParamMap.get('invalid') === 'true')
      this.errorMessage = 'El enlace ha caducado o no existe. Solicita un nuevo cambio de contraseña.';
  }

  solicitar(): void {
    if (this.solicitudForm.invalid) {
      this.solicitudForm.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    const neutro = 'Si el correo indicado está registrado, recibirás un mensaje con instrucciones.';
    this.usuarioService.solicitarNuevaPassword(this.solicitudForm.value.email!).subscribe({
      next: () => { this.isSubmitting = false; this.mensaje = neutro; },
      error: () => { this.isSubmitting = false; this.mensaje = neutro; }
    });
  }

  cambiar(): void {
    if (this.nuevaForm.invalid || !this.token) {
      this.nuevaForm.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    this.errorMessage = '';
    const { password, passwordConfirmation } = this.nuevaForm.value;
    this.usuarioService.crearNuevaPassword(this.token, password!, passwordConfirmation!).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.router.navigate(['/login'], { queryParams: { passwordChanged: true } });
      },
      error: (err: HttpErrorResponse) => {
        this.isSubmitting = false;
        // Mensaje conjunto: no se revela si el token caducó o no existe
        this.errorMessage = err.status === 400
          ? 'El enlace ha caducado o no existe. Solicita un nuevo cambio de contraseña.'
          : 'Error en el servidor. Inténtalo más tarde.';
      }
    });
  }
}
