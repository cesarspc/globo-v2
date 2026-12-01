import { HttpClient } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';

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
  imports: [DatePipe],
  templateUrl: './convocatorias.html',
})
export class Convocatorias {
  protected readonly convocatorias = signal<Convocatoria[] | null>(null);
  protected readonly error = signal(false);

  constructor() {
    inject(HttpClient).get<Convocatoria[]>('/api/interacciones', {
      params: { estado: 'VIGENTE', esAplicacion: true },
    }).subscribe({
      next: (convocatorias) => this.convocatorias.set(convocatorias),
      error: () => this.error.set(true),
    });
  }
}
