import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { Router } from '@angular/router';
import { RegistroRequest, UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './registro.component.html',
  styleUrl: './registro.component.scss'
})
export class RegistroComponent {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsuarioService);
  private readonly router = inject(Router);
  private emailRegistrado = '';

  // Regex: Mínimo 8 caracteres, al menos 1 letra mayúscula, 1 minúscula y 1 número
  private readonly passwordPattern = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

  registroForm: FormGroup = this.fb.group({
    nombre: ['', Validators.required],
    apellidos: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    municipio: ['', Validators.required],
    latitud: [0, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitud: [0, [Validators.required, Validators.min(-180), Validators.max(180)]],
    pwd1: ['', [Validators.required, Validators.pattern(this.passwordPattern)]],
    pwd2: ['', Validators.required]
  }, { validators: this.passwordMatchValidator });

  /** Mostrar/ocultar las contraseñas (botón del ojo) */
  showPwd = false;
  localizando = false;
  ubicacionError = '';

  /** Rellena latitud y longitud con la posición actual (API Geolocation del navegador). */
  usarMiUbicacion(): void {
    this.ubicacionError = '';
    if (!navigator.geolocation) {
      this.ubicacionError = 'Tu navegador no permite obtener la ubicación.';
      return;
    }
    this.localizando = true;
    navigator.geolocation.getCurrentPosition(
      pos => {
        this.localizando = false;
        this.registroForm.patchValue({
          latitud: Number(pos.coords.latitude.toFixed(6)),
          longitud: Number(pos.coords.longitude.toFixed(6))
        });
        this.f['latitud'].markAsTouched();
        this.f['longitud'].markAsTouched();
      },
      () => {
        this.localizando = false;
        this.ubicacionError = 'No se ha podido obtener la ubicación. Revisa los permisos del navegador o escríbela a mano.';
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  }

  successMessage = '';
  errorMessage = '';
  isSubmitting = false;

  get f() {
    return this.registroForm.controls;
  }

  passwordMatchValidator(control: AbstractControl): ValidationErrors | null {
    const pwd1 = control.get('pwd1')?.value;
    const pwd2 = control.get('pwd2')?.value;
    return pwd1 === pwd2 ? null : { passwordMismatch: true };
  }

  onSubmit(): void {
    if (this.registroForm.invalid) {
      this.registroForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    const request = this.registroForm.value as RegistroRequest;
    const emailRegistrado = request.email;

    this.usuarioService.registerMunicipio(request).subscribe({
      next: () => {
        this.successMessage = `¡Registro completado con éxito! Se ha enviado un correo de confirmación a ${emailRegistrado}. Debes abrir el correo y pulsar en el enlace de confirmación antes de poder iniciar sesión.`;
        this.errorMessage = '';
        this.isSubmitting = false;
        this.emailRegistrado = emailRegistrado;
        this.registroForm.reset({ latitud: 0, longitud: 0 });
      },
      error: (err: HttpErrorResponse) => {
        // beusu devuelve {status, error, message} (DA-ERR-01): 404 municipio inexistente, 409 cuenta ya activa
        this.errorMessage = err.error?.message ?? 'Error en el servidor al realizar el registro.';
        this.successMessage = '';
        this.isSubmitting = false;
      }
    });
  }

  irALogin(): void {
    this.router.navigate(['/login'], { queryParams: this.emailRegistrado ? { email: this.emailRegistrado } : {} });
  }
}
