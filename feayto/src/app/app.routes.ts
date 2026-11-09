import { Routes } from '@angular/router';
import { LoginComponent } from './login/login.component';
import { RegistroComponent } from './registro/registro.component';
import { MenuComponent } from './menu/menu.component';
import { NuevaContrasenaComponent } from './nueva-contrasena/nueva-contrasena.component';
import { authGuard } from './guards/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'login', pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'registro', component: RegistroComponent },
  // Enlace del correo de recuperación de contraseña (app.email.password-reset-url)
  { path: 'new-password', component: NuevaContrasenaComponent },
  { path: 'menu', component: MenuComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: 'login' }
];
