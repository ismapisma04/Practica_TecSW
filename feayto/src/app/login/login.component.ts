import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { UsurioService } from '../services/usurio.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss'
})
export class LoginComponent implements OnInit, OnChanges {
  @Input() registeredEmail = '';
  @Input() confirmationSuccessMessage = '';
  @Output() goToRegister = new EventEmitter<void>();
  @Output() loginExitoso = new EventEmitter<string>();

  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsurioService);

  loginForm: FormGroup = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required]
  });

  errorMessage = '';
  isSubmitting = false;

  get f() {
    return this.loginForm.controls;
  }

  ngOnInit(): void {
    if (this.registeredEmail) {
      this.loginForm.patchValue({ email: this.registeredEmail });
    }
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['registeredEmail'] && changes['registeredEmail'].currentValue) {
      this.loginForm.patchValue({ email: changes['registeredEmail'].currentValue });
    }
  }

  onSubmit(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.errorMessage = '';

    const { email, password } = this.loginForm.value;

    this.usuarioService.login(email, password).subscribe({
      next: (token: string) => {
        this.isSubmitting = false;
        this.usuarioService.setUsuario({ email, token });
        this.loginExitoso.emit(token);
      },
      error: (err: HttpErrorResponse) => {
        this.isSubmitting = false;
        if (err.status === 400 || err.status === 401) {
          this.errorMessage = 'Credenciales incorrectas o cuenta no confirmada. Por favor, revisa tu correo para confirmar tu cuenta antes de iniciar sesión.';
        } else {
          this.errorMessage = 'Error en el servidor al intentar iniciar sesión. Inténtalo más tarde.';
        }
      }
    });
  }
}
