import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Paginador } from '../compartido/paginador';
import { PaginacionDeInteracciones } from '../compartido/paginacion';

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
  imports: [MatFormFieldModule, MatInputModule, MatButtonModule, Paginador],
  templateUrl: './mis-convenios.html',
})
export class MisConvenios {
  protected readonly paginacion = new PaginacionDeInteracciones<InteraccionDeLaEmpresa>();

  protected buscar(evento: Event, nombre: string): void {
    evento.preventDefault();
    const aliado = nombre.trim();
    if (!aliado) {
      return;
    }
    this.paginacion.buscar({ aliado });
  }

  protected entidades(i: InteraccionDeLaEmpresa): string {
    return i.entidades.map((e) => e.nombre).join(', ');
  }

  protected valor(i: InteraccionDeLaEmpresa): string {
    return typeof i.valorTotal === 'number' ? i.valorTotal.toLocaleString('es-CO') : '';
  }
}
