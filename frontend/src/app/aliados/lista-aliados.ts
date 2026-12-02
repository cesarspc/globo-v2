import { Component, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTableModule } from '@angular/material/table';
import { Paginador } from '../compartido/paginador';
import { ListaConFiltros, unicosOrdenados } from '../compartido/lista-con-filtros';

interface Aliado {
  nombre: string;
  pais: string;
  naturaleza: string;
  interacciones: number;
}

@Component({
  selector: 'app-lista-aliados',
  imports: [MatTableModule, MatFormFieldModule, MatInputModule, MatButtonModule, Paginador],
  templateUrl: './lista-aliados.html',
})
export class ListaAliados extends ListaConFiltros<Aliado> {
  protected readonly columnas = [
    { id: 'nombre', titulo: 'Nombre' },
    { id: 'pais', titulo: 'País' },
    { id: 'naturaleza', titulo: 'Naturaleza' },
    { id: 'interacciones', titulo: 'Interacciones' },
  ];
  protected readonly ids = this.columnas.map((c) => c.id);
  protected readonly opciones = signal<Record<string, string[]>>({ pais: [], naturaleza: [] });

  constructor() {
    super('/api/aliados');
    this.iniciar();
  }

  protected calcularOpciones(datos: Aliado[]): void {
    this.opciones.set({
      pais: unicosOrdenados(datos.map((a) => a.pais)),
      naturaleza: unicosOrdenados(datos.map((a) => a.naturaleza)),
    });
  }
}
