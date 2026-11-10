import { Component, inject } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { CommonModule } from '@angular/common';
import { filter } from 'rxjs';

import { UsuarioService } from './services/usuario.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, CommonModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  title = 'feus';

  public usuarioService = inject(UsuarioService);
  private readonly router = inject(Router);

  /** Las pestañas Login/Registro solo se muestran fuera de /alquilar. */
  enZonaPrivada = false;

  constructor() {
    this.router.events
      .pipe(filter(e => e instanceof NavigationEnd))
      .subscribe(e => {
        this.enZonaPrivada = (e as NavigationEnd).urlAfterRedirects.startsWith('/alquilar');
      });
  }
}
