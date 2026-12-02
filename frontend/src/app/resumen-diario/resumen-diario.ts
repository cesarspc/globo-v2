import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { exhaustMap, takeWhile, timer } from 'rxjs';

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
const ETAPAS = {
  FUENTES: 'Consultando las fuentes de cooperación…',
  SELECCION: 'Seleccionando novedades y descartando duplicados…',
  REDACCION: 'La IA relaciona las novedades con las prioridades de Bogotá…',
  PUBLICACION: 'Guardando la nueva edición…',
  LISTA: 'La edición de hoy está actualizada.',
  SIN_NOVEDADES: 'La revisión no encontró novedades para publicar. Se conserva la edición visible.',
  ERROR: 'No se pudo actualizar la edición. Puedes volver a intentarlo.',
};
type Etapa = keyof typeof ETAPAS;
const enCurso = (etapa?: Etapa | null) =>
  etapa === 'FUENTES' || etapa === 'SELECCION' || etapa === 'REDACCION' || etapa === 'PUBLICACION';

interface Resumen {
  edicion: Edicion | null;
  actualizacionPendiente?: boolean;
  puedeRegenerar?: boolean;
  etapa?: Etapa | null;
}

const URL_RESUMEN = '/api/interno/resumen-diario';

@Component({
  selector: 'app-resumen-diario',
  imports: [DatePipe, RouterLink],
  templateUrl: './resumen-diario.html',
  styleUrl: './resumen-diario.scss',
})
export class ResumenDiario {
  readonly enPanel = input(false);
  private readonly http = inject(HttpClient);
  private readonly destruir = inject(DestroyRef);

  /** Indefinido mientras carga; nulo cuando todavía no hay ninguna edición. */
  protected readonly edicion = signal<Edicion | null | undefined>(undefined);
  protected readonly pendiente = signal(false);
  protected readonly error = signal(false);
  protected readonly puedeRegenerar = signal(false);
  protected readonly etapa = signal<Etapa | null>(null);
  protected readonly solicitando = signal(false);
  protected readonly actualizando = computed(() => this.solicitando() || enCurso(this.etapa()));
  protected readonly progreso = computed(() => {
    const etapa = this.etapa();
    return this.solicitando() ? 'Iniciando la actualización…' : etapa ? ETAPAS[etapa] : '';
  });

  constructor() {
    this.http.get<Resumen>(URL_RESUMEN).pipe(takeUntilDestroyed()).subscribe({
      next: (datos) => {
        this.mostrar(datos);
        if (enCurso(datos.etapa)) this.seguirAvance();
      },
      error: () => this.error.set(true),
    });
  }

  protected regenerar(): void {
    if (this.actualizando()) return;
    this.solicitando.set(true);
    this.http.post<void>(URL_RESUMEN + '/regenerar', {}).pipe(takeUntilDestroyed(this.destruir)).subscribe({
      next: () => {
        this.etapa.set('FUENTES');
        this.solicitando.set(false);
        this.seguirAvance();
      },
      error: () => {
        this.solicitando.set(false);
        this.etapa.set('ERROR');
      },
    });
  }

  private seguirAvance(): void {
    timer(0, 1200).pipe(
      exhaustMap(() => this.http.get<Resumen>(URL_RESUMEN)),
      takeWhile(datos => enCurso(datos.etapa), true),
      takeUntilDestroyed(this.destruir),
    ).subscribe({
      next: datos => this.mostrar(datos),
      error: () => this.etapa.set('ERROR'),
    });
  }

  private mostrar(datos: Resumen): void {
    this.edicion.set(datos.edicion);
    this.pendiente.set(datos.actualizacionPendiente === true);
    this.puedeRegenerar.set(datos.puedeRegenerar === true);
    this.etapa.set(datos.etapa ?? null);
    this.error.set(false);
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
