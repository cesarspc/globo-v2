import { DatePipe } from '@angular/common';
import { Component } from '@angular/core';
import { Paginador } from '../compartido/paginador';
import { PaginacionDeInteracciones } from '../compartido/paginacion';


interface Convocatoria {
  codigo: string;
  nombre: string;
  descripcion: string | null;
  aliados: { nombre: string; nacionalidad: string }[];
  fechaInicio: string | null;
  fechaFinalizacion: string | null;
  enlacePostulacion: string | null;
}

@Component({
  selector: 'app-convocatorias',
  imports: [DatePipe, Paginador],
  templateUrl: './convocatorias.html',
})
export class Convocatorias {
  protected readonly paginacion = new PaginacionDeInteracciones<Convocatoria>();

  constructor() {
    this.paginacion.buscar({ estado: 'VIGENTE', esAplicacion: 'true' });
  }
}
