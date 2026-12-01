import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';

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
  templateUrl: './temas.html',
})
export class Temas {
  private readonly http = inject(HttpClient);

  protected readonly temas = signal<Tema[]>([]);
  protected readonly abierto = signal<string | null>(null);
  protected readonly interacciones = signal<InteraccionDelTema[]>([]);

  constructor() {
    this.http.get<{ temas: Tema[] }>('/api/temas').subscribe((datos) => this.temas.set(datos.temas));
  }

  protected abrir(programa: string): void {
    this.abierto.set(programa);
    this.interacciones.set([]);
    this.http
      .get<InteraccionDelTema[]>('/api/interacciones', { params: { programa } })
      .subscribe((lista) => {
        // Si mientras tanto se abrió otro tema, esta respuesta ya no corresponde.
        if (this.abierto() === programa) {
          this.interacciones.set(lista);
        }
      });
  }

  protected nombres(i: InteraccionDelTema): string {
    return i.aliados.map((a) => a.nombre).join(', ');
  }
}
