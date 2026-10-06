import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { MapaComponent } from './mapa/mapa.component';
import { CrearVehiculosComponent } from './crear-vehiculos/crear-vehiculos.component';
import { RegistroComponent } from './registro/registro.component';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, MapaComponent, CrearVehiculosComponent, RegistroComponent, CommonModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  title = 'feayto';
  selectedOption = 0;
  isRegistered = false; // Controla si se muestra el registro o las opciones

  select(option: number): void {
    this.selectedOption = option;
  }

  // Método que se activa cuando el registro es exitoso
  onRegistroExitoso(): void {
    this.isRegistered = true;
  }
}