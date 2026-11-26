import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, ViewChild, inject } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { Router } from '@angular/router';
import { RegistroRequest, UsuarioService } from '../services/usuario.service';
import { FirmaPadComponent } from '../firma-pad/firma-pad.component';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FirmaPadComponent],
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
    pwd1: ['', [Validators.required, Validators.pattern(this.passwordPattern)]],
    pwd2: ['', Validators.required],
    // Data URL PNG que emite el canvas; null mientras no haya firma
    firma: ['', Validators.required]
  }, { validators: this.passwordMatchValidator });

  @ViewChild(FirmaPadComponent) private firmaPad?: FirmaPadComponent;

  /** Mostrar/ocultar las contraseñas (botón del ojo) */
  showPwd = false;
  successMessage = '';
  errorMessage = '';
  isSubmitting = false;

  get f() {
    return this.registroForm.controls;
  }

  onFirma(firma: string | null): void {
    this.f['firma'].setValue(firma ?? '');
    this.f['firma'].markAsTouched();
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

    this.usuarioService.registerCiudadano(request).subscribe({
      next: () => {
        this.successMessage = `¡Registro completado con éxito! Se ha enviado un correo de confirmación a ${emailRegistrado}. Debes abrir el correo y pulsar en el enlace de confirmación antes de poder iniciar sesión.`;
        this.errorMessage = '';
        this.isSubmitting = false;
        this.emailRegistrado = emailRegistrado;
        this.registroForm.reset();
        this.firmaPad?.limpiar();
      },
      error: (err: HttpErrorResponse) => {
        // beusu devuelve {status, error, message} (DA-ERR-01): 409 cuenta ya activa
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
