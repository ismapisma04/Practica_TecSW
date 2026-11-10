import { Component, OnInit } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { VehiculoService } from '../services/vehiculo.service';
import { VehiculoDto } from '../model/VehiculoDto';

@Component({
  selector: 'app-crear-vehiculos',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  templateUrl: './crear-vehiculos.component.html',
  styleUrl: './crear-vehiculos.component.scss'
})
export class CrearVehiculosComponent implements OnInit {

  readonly MAX = 5;
  numberOfVehicles: number = 5;
  vehiculos: VehiculoDto[] = [];
  isCreating = false;
  ultimosCreados = 0;

  constructor(private service: VehiculoService) {}

  ngOnInit(): void {
    this.getVehiculos();
  }

  get asignados(): number {
    return this.vehiculos.filter(v => !!v.municipio).length;
  }

  get sinAsignar(): number {
    return this.vehiculos.length - this.asignados;
  }

  get bateriaMedia(): number {
    if (!this.vehiculos.length) return 0;
    return this.vehiculos.reduce((s, v) => s + (v.bateria ?? 0), 0) / this.vehiculos.length;
  }

  cambiarCantidad(delta: number): void {
    const n = (Number(this.numberOfVehicles) || 0) + delta;
    this.numberOfVehicles = Math.min(this.MAX, Math.max(1, n));
  }

  createVehicles() {
    this.isCreating = true;
    const cantidad = this.numberOfVehicles;
    this.service.createVehicles(cantidad).subscribe({
      next: () => {
        this.isCreating = false;
        this.ultimosCreados = cantidad;
        this.getVehiculos();
      },
      error: error => {
        this.isCreating = false;
        // alert() se mantiene: lo comprueban las pruebas E2E ("se admiten como máximo 5")
        alert(error.error?.message ?? 'No se han podido crear los vehículos');
      }
    });
  }

  getVehiculos() {
    this.service.getVehiculos().subscribe(ok => {
      this.vehiculos = ok;
    });
  }

  claseBateria(b: number): string {
    return b >= 60 ? 'alta' : b >= 25 ? 'media' : 'baja';
  }
}
