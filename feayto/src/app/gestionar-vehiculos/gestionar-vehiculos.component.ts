import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { GestionService } from '../services/gestion.service';
import { Bici } from '../model/Gestion';
import { claseBateria, mensajeError } from '../shared';

type Filtro = 'todas' | 'activas' | 'inactivas' | 'ruta';

/** Caso de uso Gestionar bicicleta (RN-BIC-04): estado activo/inactivo y observación. */
@Component({
  selector: 'app-gestionar-vehiculos',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  templateUrl: './gestionar-vehiculos.component.html'
})
export class GestionarVehiculosComponent implements OnInit {
  private gestion = inject(GestionService);
  readonly claseBateria = claseBateria;

  bicis: Bici[] = [];
  filtro: Filtro = 'todas';
  editando?: number;
  borrador = { activo: true, observacion: '' };
  guardando = false;
  ok = '';
  error = '';

  readonly sugerencias = ['Pinchada', 'Robada', 'Freno defectuoso', 'Batería dañada', 'En revisión'];

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.gestion.misBicis().subscribe({
      next: b => this.bicis = b.filter(x => !x.preasignada),
      error: (e: HttpErrorResponse) => this.error = mensajeError(e)
    });
  }

  get visibles(): Bici[] {
    switch (this.filtro) {
      case 'activas': return this.bicis.filter(b => b.activo);
      case 'inactivas': return this.bicis.filter(b => !b.activo);
      case 'ruta': return this.bicis.filter(b => b.alquilada);
      default: return this.bicis;
    }
  }

  contar(f: Filtro): number {
    const actual = this.filtro;
    this.filtro = f;
    const n = this.visibles.length;
    this.filtro = actual;
    return n;
  }

  editar(b: Bici): void {
    this.editando = b.id;
    this.borrador = { activo: b.activo, observacion: b.observacion ?? '' };
    this.ok = '';
    this.error = '';
  }

  guardar(b: Bici): void {
    this.guardando = true;
    this.gestion.cambiarEstado(b.id, this.borrador.activo, this.borrador.observacion).subscribe({
      next: nueva => {
        this.guardando = false;
        this.bicis = this.bicis.map(x => x.id === nueva.id ? nueva : x);
        this.editando = undefined;
        this.ok = `Bicicleta ${nueva.matricula} actualizada.`;
      },
      error: (e: HttpErrorResponse) => {
        this.guardando = false;
        this.error = mensajeError(e);
      }
    });
  }
}
