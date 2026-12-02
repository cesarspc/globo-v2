import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

interface Novedad {
  tipo: 'CONVOCATORIA' | 'NOTICIA' | 'RECONOCIMIENTO';
  titulo: string;
  fecha: string;
  fuenteNombre: string;
  fuenteUrl: string;
  relevancia: string;
  contacto: string | null;
  plazo: string | null;
  respondeA?: string | null;
}

interface Edicion {
  fecha: string;
  ejemplo: boolean;
  novedades: Novedad[];
}

const TIPOS = { CONVOCATORIA: 'Convocatoria', NOTICIA: 'Noticia', RECONOCIMIENTO: 'Reconocimiento' };

@Component({
  selector: 'app-resumen-diario',
  imports: [DatePipe, RouterLink],
  templateUrl: './resumen-diario.html',
})
export class ResumenDiario {
  private readonly http = inject(HttpClient);

  /** Indefinido mientras carga; nulo cuando todavía no hay ninguna edición. */
  protected readonly edicion = signal<Edicion | null | undefined>(undefined);
  protected readonly pendiente = signal(false);
  protected readonly error = signal(false);

  constructor() {
    this.http.get<{ edicion: Edicion | null; actualizacionPendiente?: boolean }>('/api/interno/resumen-diario').subscribe({
      next: (datos) => {
        this.edicion.set(datos.edicion);
        this.pendiente.set(datos.actualizacionPendiente === true);
      },
      error: () => this.error.set(true),
    });
  }

  protected tipo(novedad: Novedad): string {
    return TIPOS[novedad.tipo];
  }
}
