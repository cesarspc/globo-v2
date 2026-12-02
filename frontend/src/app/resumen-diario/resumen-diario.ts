import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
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
  styleUrl: './resumen-diario.scss',
})
export class ResumenDiario {
  readonly enPanel = input(false);
  private readonly http = inject(HttpClient);

  /** Indefinido mientras carga; nulo cuando todavía no hay ninguna edición. */
  protected readonly edicion = signal<Edicion | null | undefined>(undefined);
  protected readonly pendiente = signal(false);
  protected readonly error = signal(false);

  constructor() {
    this.http.get<{ edicion: Edicion | null; actualizacionPendiente?: boolean }>('/api/interno/resumen-diario')
      .pipe(takeUntilDestroyed()).subscribe({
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

  protected ods(novedad: Novedad): number | null {
    const tema = (novedad.titulo + ' ' + (novedad.respondeA ?? '')).normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
    const reglas: [RegExp, number][] = [
      [/\b(salud|sanitari\w*|hospital\w*)\b/, 3],
      [/\b(educacion|escuela\w*|docente\w*)\b/, 4],
      [/\b(mujer\w*|genero)\b/, 5],
      [/\b(agua|saneamiento|acueducto)\b/, 6],
      [/\b(empleo|emprendimiento|trabajo decente)\b/, 8],
      [/\b(movilidad|ciclorruta\w*|transporte|vivienda|urbanismo)\b/, 11],
      [/\b(clima\w*|inundacion\w*|resiliencia)\b/, 13],
    ];
    return reglas.find(([patron]) => patron.test(tema))?.[1] ?? null;
  }
}
