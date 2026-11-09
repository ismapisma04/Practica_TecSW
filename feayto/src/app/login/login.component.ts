import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss'
})
export class LoginComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsuarioService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  loginForm: FormGroup = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    pwd: ['', Validators.required]
  });

  confirmationSuccessMessage = '';
  errorMessage = '';
  isSubmitting = false;

  get f() {
    return this.loginForm.controls;
  }

  ngOnInit(): void {
    // Si ya hay sesión válida en memoria, no tiene sentido mostrar el login
    if (this.usuarioService.getUsuarioActual()) {
      this.router.navigate(['/menu']);
      return;
    }
    const params = this.route.snapshot.queryParamMap;
    if (params.get('confirmed') === 'true') {
      this.confirmationSuccessMessage = '¡Tu cuenta ha sido confirmada correctamente! Ya puedes iniciar sesión.';
    }
    if (params.get('passwordChanged') === 'true') {
      this.confirmationSuccessMessage = 'Contraseña cambiada correctamente. Ya puedes iniciar sesión.';
    }
    const email = params.get('email');
    if (email) {
      this.loginForm.patchValue({ email });
    }
  }

  onSubmit(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.errorMessage = '';

    const { email, pwd } = this.loginForm.value;

    // 1) beusu genera el token  2) se valida y se carga el usuario  3) /menu
    this.usuarioService.login(email, pwd)
      .pipe(switchMap(() => this.usuarioService.autoLogin()))
      .subscribe({
        next: () => {
          this.isSubmitting = false;
          this.router.navigate(['/menu']);
        },
        error: (err: HttpErrorResponse) => {
          this.isSubmitting = false;
          this.usuarioService.limpiarSesion();
          if (err.status === 401) {
            this.errorMessage = 'Credenciales incorrectas.';
          } else if (err.status === 403) {
            this.errorMessage = 'Tu cuenta no está confirmada. Revisa tu correo y pulsa el enlace de confirmación.';
          } else {
            this.errorMessage = err.error?.message ?? 'Error en el servidor al intentar iniciar sesión. Inténtalo más tarde.';
          }
        }
      });
  }
}
