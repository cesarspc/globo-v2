import { Component, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTableModule } from '@angular/material/table';
import { Paginador } from '../compartido/paginador';
import { ListaConFiltros, unicosOrdenados } from '../compartido/lista-con-filtros';

interface Entidad {
  nombre: string;
  sector: string;
  interacciones: number;
}

@Component({
  selector: 'app-lista-entidades',
  imports: [MatTableModule, MatFormFieldModule, MatInputModule, MatButtonModule, Paginador],
  templateUrl: './lista-entidades.html',
})
export class ListaEntidades extends ListaConFiltros<Entidad> {
  protected readonly columnas = [
    { id: 'nombre', titulo: 'Nombre' },
    { id: 'sector', titulo: 'Sector' },
    { id: 'interacciones', titulo: 'Interacciones' },
  ];
  protected readonly ids = this.columnas.map((c) => c.id);
  protected readonly sectores = signal<string[]>([]);

  constructor() {
    super('/api/entidades');
    this.iniciar();
  }

  protected calcularOpciones(datos: Entidad[]): void {
    this.sectores.set(unicosOrdenados(datos.map((e) => e.sector)));
  }
}
