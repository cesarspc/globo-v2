import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Paginador } from '../compartido/paginador';
import { PaginacionLocal, PaginacionDeInteracciones } from '../compartido/paginacion';

interface Tema {
  programa: string;
  interacciones: number;
  aliados: number;
}

interface InteraccionDelTema {
  codigo: string;
  nombre: string;
  estado: string;
  aliados: { nombre: string }[];
}

@Component({
  selector: 'app-temas',
  imports: [Paginador],
  templateUrl: './temas.html',
})
export class Temas {
  private readonly http = inject(HttpClient);

  protected readonly temas = signal<Tema[]>([]);
  protected readonly abierto = signal<string | null>(null);
  protected readonly paginacionTemas = new PaginacionLocal(this.temas);
  protected readonly paginacion = new PaginacionDeInteracciones<InteraccionDelTema>();

  constructor() {
    this.http.get<{ temas: Tema[] }>('/api/temas').subscribe((datos) => this.temas.set(datos.temas));
  }

  protected abrir(programa: string): void {
    this.abierto.set(programa);
    this.paginacion.buscar({ programa });
  }

  protected nombres(i: InteraccionDelTema): string {
    return i.aliados.map((a) => a.nombre).join(', ');
  }
}
