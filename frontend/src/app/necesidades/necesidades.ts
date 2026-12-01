import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';

interface Necesidad {
  id: number;
  titulo: string;
  descripcion: string;
  contacto: string | null;
}

@Component({
  selector: 'app-necesidades',
  templateUrl: './necesidades.html',
})
export class Necesidades {
  protected readonly necesidades = signal<Necesidad[] | null>(null);
  protected readonly error = signal(false);

  constructor() {
    inject(HttpClient).get<Necesidad[]>('/api/necesidades').subscribe({
      next: (necesidades) => this.necesidades.set(necesidades),
      error: () => this.error.set(true),
    });
  }
}
