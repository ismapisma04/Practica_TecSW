import { Routes } from '@angular/router';
import { LoginComponent } from './login/login.component';
import { RegistroComponent } from './registro/registro.component';
import { NuevaContrasenaComponent } from './nueva-contrasena/nueva-contrasena.component';
import { AlquilarComponent } from './alquilar/alquilar.component';
import { authGuard } from './guards/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'login', pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'registro', component: RegistroComponent },
  // Enlace del correo de recuperación (beusu valida el token y redirige aquí)
  { path: 'new-password', component: NuevaContrasenaComponent },
  { path: 'alquilar', component: AlquilarComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: 'login' }
];
