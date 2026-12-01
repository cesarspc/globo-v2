import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTableModule } from '@angular/material/table';

interface Aliado {
  nombre: string;
  pais: string;
  naturaleza: string;
  interacciones: number;
}

@Component({
  selector: 'app-lista-aliados',
  imports: [MatTableModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './lista-aliados.html',
})
export class ListaAliados {
  private readonly http = inject(HttpClient);

  protected readonly columnas = [
    { id: 'nombre', titulo: 'Nombre' },
    { id: 'pais', titulo: 'País' },
    { id: 'naturaleza', titulo: 'Naturaleza' },
    { id: 'interacciones', titulo: 'Interacciones' },
  ];
  protected readonly ids = this.columnas.map((c) => c.id);
  protected readonly aliados = signal<Aliado[]>([]);
  protected readonly cargado = signal(false);
  protected readonly opciones = signal<Record<string, string[]>>({ pais: [], naturaleza: [] });
  private filtros: Record<string, string> = {};

  constructor() {
    this.cargar(true);
  }

  protected buscar(evento: Event, texto: string): void {
    evento.preventDefault();
    this.filtrar('texto', texto.trim());
  }

  protected filtrar(filtro: string, valor: string): void {
    if (valor) {
      this.filtros[filtro] = valor;
    } else {
      delete this.filtros[filtro];
    }
    this.cargar(false);
  }

  private cargar(esCargaInicial: boolean): void {
    this.cargado.set(false);
    this.http.get<Aliado[]>('/api/aliados', { params: this.filtros }).subscribe((datos) => {
      this.aliados.set(datos);
      this.cargado.set(true);
      if (esCargaInicial) {
        const unicos = (valores: string[]) => [...new Set(valores)].sort((a, b) => a.localeCompare(b));
        this.opciones.set({
          pais: unicos(datos.map((a) => a.pais)),
          naturaleza: unicos(datos.map((a) => a.naturaleza)),
        });
      }
    });
  }
}
