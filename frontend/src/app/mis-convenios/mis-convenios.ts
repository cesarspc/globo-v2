import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

interface InteraccionDeLaEmpresa {
  codigo: string;
  nombre: string;
  tipoColaboracion: string;
  tipoInstrumento: string;
  estado: string;
  fechaInicio: string;
  fechaFinalizacion: string | null;
  valorTotal: number | null;
  entidades: { nombre: string }[];
}

@Component({
  selector: 'app-mis-convenios',
  imports: [MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './mis-convenios.html',
})
export class MisConvenios {
  private readonly http = inject(HttpClient);

  protected readonly resultados = signal<InteraccionDeLaEmpresa[]>([]);
  /** Verdadero cuando ya llegó la respuesta a la última búsqueda; antes no se muestra "sin resultados". */
  protected readonly buscado = signal(false);

  protected buscar(evento: Event, nombre: string): void {
    evento.preventDefault();
    const aliado = nombre.trim();
    if (!aliado) {
      return;
    }
    this.buscado.set(false);
    this.http
      .get<InteraccionDeLaEmpresa[]>('/api/interacciones', { params: { aliado } })
      .subscribe((lista) => {
        this.resultados.set(lista);
        this.buscado.set(true);
      });
  }

  protected entidades(i: InteraccionDeLaEmpresa): string {
    return i.entidades.map((e) => e.nombre).join(', ');
  }

  protected valor(i: InteraccionDeLaEmpresa): string {
    return typeof i.valorTotal === 'number' ? i.valorTotal.toLocaleString('es-CO') : '';
  }
}
