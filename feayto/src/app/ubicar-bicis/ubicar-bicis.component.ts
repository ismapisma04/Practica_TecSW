import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { forkJoin } from 'rxjs';
import { GestionService } from '../services/gestion.service';
import { Bici, Estacion } from '../model/Gestion';
import { claseBateria, mensajeError } from '../shared';

/** Caso de uso Ubicar bicicletas (RN-EST-02, RN-EST-03). */
@Component({
  selector: 'app-ubicar-bicis',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './ubicar-bicis.component.html'
})
export class UbicarBicisComponent implements OnInit {
  private gestion = inject(GestionService);
  readonly claseBateria = claseBateria;

  estaciones: Estacion[] = [];
  bicis: Bici[] = [];
  estacion?: Estacion;
  marcadas = new Set<number>();
  guardando = false;
  ok = '';
  error = '';

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    forkJoin([this.gestion.estaciones(), this.gestion.misBicis()]).subscribe({
      next: ([e, b]) => {
        this.estaciones = e;
        this.bicis = b.filter(x => !x.preasignada && !x.alquilada);
        if (this.estacion) this.estacion = e.find(x => x.id === this.estacion!.id);
      },
      error: (e: HttpErrorResponse) => this.error = mensajeError(e)
    });
  }

  libres(e: Estacion): number {
    return e.capacidad - e.aparcadas - e.enCamino;
  }

  /** Bicis que se pueden mover a la estación elegida (las que no están ya en ella) */
  get candidatas(): Bici[] {
    return this.bicis.filter(b => b.estacionId !== this.estacion?.id);
  }

  elegir(e: Estacion): void {
    this.estacion = e;
    this.marcadas.clear();
    this.ok = '';
    this.error = '';
  }

  alternar(b: Bici): void {
    this.marcadas.has(b.id) ? this.marcadas.delete(b.id) : this.marcadas.add(b.id);
  }

  ubicar(): void {
    if (!this.estacion || this.marcadas.size === 0) return;
    this.guardando = true;
    this.error = '';
    this.ok = '';
    const n = this.marcadas.size;
    this.gestion.ubicar(this.estacion.id, [...this.marcadas]).subscribe({
      next: e => {
        this.guardando = false;
        this.ok = `${n} ${n === 1 ? 'bicicleta ubicada' : 'bicicletas ubicadas'} en «${e.nombre}».`;
        this.marcadas.clear();
        this.estacion = e;
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.guardando = false;
        this.error = mensajeError(e);
      }
    });
  }
}
