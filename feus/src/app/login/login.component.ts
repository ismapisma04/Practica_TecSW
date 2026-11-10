import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { of, switchMap } from 'rxjs';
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

  /** Mostrar/ocultar la contraseña (botón del ojo) */
  showPwd = false;

  /** Segundo paso del login cuando la cuenta tiene 2FA activado */
  paso2FA = false;
  codigo2FA = '';

  confirmationSuccessMessage = '';
  errorMessage = '';
  isSubmitting = false;

  get f() {
    return this.loginForm.controls;
  }

  ngOnInit(): void {
    // Si ya hay sesión válida en memoria, no tiene sentido mostrar el login
    if (this.usuarioService.getUsuarioActual()) {
      this.router.navigate(['/alquilar']);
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
    const code = this.paso2FA ? Number(this.codigo2FA) : undefined;
    if (this.paso2FA && !/^\d{6}$/.test(this.codigo2FA)) {
      this.isSubmitting = false;
      this.errorMessage = 'Introduce los 6 dígitos de tu aplicación de autenticación.';
      return;
    }

    // 1) beusu genera el token (o pide el 2FA)  2) se valida y se carga el usuario  3) /menu
    this.usuarioService.login(email, pwd, code)
      .pipe(switchMap(res => {
        if (res.requires2FA) return of(null);
        if (res.tipo !== 'CIUDADANO') throw { status: 'empleado' };
        return this.usuarioService.autoLogin();
      }))
      .subscribe({
        next: usuario => {
          this.isSubmitting = false;
          if (usuario === null) {
            this.paso2FA = true;
            this.codigo2FA = '';
            return;
          }
          this.router.navigate(['/alquilar']);
        },
        error: (err: HttpErrorResponse | { status: string }) => {
          this.isSubmitting = false;
          if (err.status === 'empleado') {
            this.usuarioService.logout();
            this.errorMessage = 'Esta aplicación es para ciudadanos. Los empleados de ayuntamiento entran por la app de gestión municipal.';
            return;
          }
          this.usuarioService.limpiarSesion();
          const e = err as HttpErrorResponse;
          if (e.status === 401) {
            this.errorMessage = this.paso2FA ? 'Código de verificación incorrecto.' : 'Credenciales incorrectas.';
          } else if (e.status === 403) {
            this.errorMessage = 'Tu cuenta no está confirmada. Revisa tu correo y pulsa el enlace de confirmación.';
          } else {
            this.errorMessage = e.error?.message ?? 'Error en el servidor al intentar iniciar sesión. Inténtalo más tarde.';
          }
        }
      });
  }

  /** Solo dígitos en el código 2FA */
  setCodigo(input: HTMLInputElement): void {
    this.codigo2FA = input.value.replace(/\D/g, '').slice(0, 6);
    input.value = this.codigo2FA;
  }

  cancelar2FA(): void {
    this.paso2FA = false;
    this.codigo2FA = '';
    this.errorMessage = '';
  }
}
