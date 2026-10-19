import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, EventEmitter, Output, inject } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { RegistroRequest, UsurioService } from '../services/usurio.service';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './registro.component.html',
  styleUrl: './registro.component.scss'
})
export class RegistroComponent {
  @Output() registroExitoso = new EventEmitter<string>();
  @Output() goToLogin = new EventEmitter<void>();

  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsurioService);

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
        this.registroForm.reset({ latitud: 0, longitud: 0 });
        this.registroExitoso.emit(emailRegistrado);
      },
      error: (err: HttpErrorResponse) => {
        this.errorMessage = err.error?.message ?? 'Error en el servidor al realizar el registro.';
        this.successMessage = '';
        this.isSubmitting = false;
      }
    });
  }
}