import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { ResumenDiario } from '../resumen-diario/resumen-diario';
import { Sesion } from './sesion';

interface Indicadores {
  totalInteracciones: number;
  interaccionesVigentes: number;
  aliados: number;
  entidades: number;
}

interface Actividad {
  codigo: string;
  fechaRegistro: string;
  nombre: string;
  estado: string;
  entidades: { nombre: string }[];
}

const ESTADOS_VISIBLES: Record<string, string> = {
  VIGENTE: 'Vigente',
  TERMINADO: 'Terminada',
  'PROPUESTA APLICACION REU INTRODUCCION': 'En propuesta',
  'NO ACEPTADO': 'No aceptada',
};

@Component({
  selector: 'app-area-interna',
  imports: [DatePipe, RouterLink, ResumenDiario],
  templateUrl: './area-interna.html',
})
export class AreaInterna {
  protected readonly sesion = inject(Sesion);
  private readonly router = inject(Router);
  private readonly http = inject(HttpClient);
  private readonly numero = new Intl.NumberFormat('es-CO');

  protected readonly indicadores = toSignal(this.http.get<Indicadores>('/api/indicadores').pipe(
    map((datos) => [
      { nombre: 'Interacciones registradas', valor: this.numero.format(datos.totalInteracciones) },
      { nombre: 'Interacciones vigentes', valor: this.numero.format(datos.interaccionesVigentes) },
      { nombre: 'Aliados', valor: this.numero.format(datos.aliados) },
      { nombre: 'Entidades distritales', valor: this.numero.format(datos.entidades) },
    ]),
    catchError(() => of(null)),
  ));

  protected readonly actividad = toSignal(this.http.get<Actividad[]>('/api/interacciones').pipe(
    map((datos) => [...datos].sort((a, b) => b.fechaRegistro.localeCompare(a.fechaRegistro)
      || b.codigo.localeCompare(a.codigo)).slice(0, 4).map((interaccion) => ({
        ...interaccion,
        estadoVisible: ESTADOS_VISIBLES[interaccion.estado] ?? interaccion.estado,
      }))),
    catchError(() => of(null)),
  ));

  protected cerrarSesion(): void {
    this.sesion.cerrar();
    void this.router.navigateByUrl('/login');
  }
}
