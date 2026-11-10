import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { GestionService } from '../services/gestion.service';
import { Estacion, MunicipioInfo, PuntoInteres } from '../model/Gestion';
import { mensajeError } from '../shared';

/** Casos de uso Especificar municipio y Ubicar estación. */
@Component({
  selector: 'app-ubicar-estaciones',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  templateUrl: './ubicar-estaciones.component.html'
})
export class UbicarEstacionesComponent implements OnInit {
  private gestion = inject(GestionService);

  info?: MunicipioInfo;
  estaciones: Estacion[] = [];
  puntos: PuntoInteres[] = [];
  busqueda = '';
  seleccionado?: PuntoInteres;
  capacidad = 10;
  nombre = '';

  cargando = false;
  creando = false;
  buscando = false;
  ok = '';
  error = '';

  ngOnInit(): void {
    this.refrescar();
  }

  refrescar(): void {
    this.gestion.municipio().subscribe({
      next: info => {
        this.info = info;
        if (info.cargado) {
          this.buscar();
          this.gestion.estaciones().subscribe(e => this.estaciones = e);
        }
      },
      error: (e: HttpErrorResponse) => this.error = mensajeError(e)
    });
  }

  cargarMunicipio(): void {
    this.cargando = true;
    this.error = '';
    this.gestion.cargarMunicipio().subscribe({
      next: r => {
        this.cargando = false;
        this.ok = `Se han cargado ${r.puntosDeInteres} puntos de interés de ${r.municipio}.`;
        this.refrescar();
      },
      error: (e: HttpErrorResponse) => {
        this.cargando = false;
        this.error = mensajeError(e);
      }
    });
  }

  buscar(): void {
    this.buscando = true;
    this.gestion.puntos(this.busqueda).subscribe({
      next: p => { this.puntos = p; this.buscando = false; },
      error: (e: HttpErrorResponse) => { this.buscando = false; this.error = mensajeError(e); }
    });
  }

  elegir(p: PuntoInteres): void {
    if (p.ocupado) return;
    this.seleccionado = p;
    this.nombre = '';
  }

  crear(): void {
    if (!this.seleccionado) return;
    this.creando = true;
    this.error = '';
    this.ok = '';
    this.gestion.crearEstacion(this.seleccionado.id, this.capacidad, this.nombre || undefined).subscribe({
      next: est => {
        this.creando = false;
        this.ok = `Estación «${est.nombre}» creada con capacidad para ${est.capacidad} bicicletas.`;
        this.seleccionado = undefined;
        this.refrescar();
      },
      error: (e: HttpErrorResponse) => {
        this.creando = false;
        this.error = mensajeError(e);
      }
    });
  }

  pct(n: number, total: number): number {
    return total > 0 ? Math.min(100, (n / total) * 100) : 0;
  }
}
