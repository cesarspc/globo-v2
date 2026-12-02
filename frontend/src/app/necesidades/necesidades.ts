import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { PaginacionLocal } from '../compartido/paginacion';
import { Paginador } from '../compartido/paginador';

interface Necesidad {
  id: number;
  titulo: string;
  descripcion: string;
  contacto: string | null;
}

@Component({
  selector: 'app-necesidades',
  imports: [Paginador],
  templateUrl: './necesidades.html',
})
export class Necesidades {
  protected readonly necesidades = signal<Necesidad[] | null>(null);
  protected readonly paginacion = new PaginacionLocal(computed(() => this.necesidades() ?? []));
  protected readonly error = signal(false);

  constructor() {
    inject(HttpClient).get<Necesidad[]>('/api/necesidades').subscribe({
      next: (necesidades) => this.necesidades.set(necesidades),
      error: () => this.error.set(true),
    });
  }
}
