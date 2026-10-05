import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { RegistroRequest, UsurioService } from '../services/usurio.service';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './registro.component.html',
  styleUrl: './registro.component.scss'
})
export class RegistroComponent {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsurioService);

  registroForm: FormGroup = this.fb.group({
    nombre: ['', Validators.required],
    apellidos: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    municipio: ['', Validators.required],
    latitud: [0, Validators.required],
    longitud: [0, Validators.required],
    pwd1: ['', Validators.required],
    pwd2: ['', Validators.required]
  });

  successMessage = '';
  errorMessage = '';

  get f() {
    return this.registroForm.controls;
  }

  onSubmit(): void {
    if (this.registroForm.invalid) {
      this.registroForm.markAllAsTouched();
      return;
    }

    const request = this.registroForm.value as RegistroRequest;

    this.usuarioService.registerMunicipio(request).subscribe({
      next: () => {
        this.successMessage = '¡Registro completado!';
        this.errorMessage = '';
        this.registroForm.reset();
      },
      error: (err: HttpErrorResponse) => {
        this.errorMessage = err.error?.message ?? 'Error en el servidor.';
        this.successMessage = '';
      }
    });
  }
}
