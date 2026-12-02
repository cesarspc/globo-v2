import { HttpClient } from '@angular/common/http';
import { computed, DestroyRef, inject, signal, Signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription } from 'rxjs';

const TAMANO = 10;

export interface ControlDePaginas {
  pagina: Signal<number>;
  total: Signal<number>;
  cargando?: Signal<boolean>;
  tamano: number;
  cambiar(pagina: number): void;
}

export class PaginacionLocal<T> implements ControlDePaginas {
  readonly tamano = TAMANO;
  private readonly indice = signal(0);
  readonly total = computed(() => this.datos().length);
  readonly pagina = computed(() => Math.min(this.indice(), Math.max(0, Math.ceil(this.total() / this.tamano) - 1)));
  readonly filas = computed(() => {
    const inicio = this.pagina() * this.tamano;
    return this.datos().slice(inicio, inicio + this.tamano);
  });

  constructor(private readonly datos: Signal<readonly T[]>) {}

  cambiar(pagina: number): void {
    this.indice.set(pagina);
  }
}

interface Respuesta<T> {
  filas: T[];
  total: number;
}

export class PaginacionDeInteracciones<T> implements ControlDePaginas {
  readonly tamano = TAMANO;
  private readonly http = inject(HttpClient);
  private readonly destruccion = inject(DestroyRef);
  private filtros: Record<string, string> = {};
  private peticion?: Subscription;
  readonly pagina = signal(0);
  readonly total = signal(0);
  readonly filas = signal<T[]>([]);
  readonly cargando = signal(false);
  readonly cargado = signal(false);
  readonly error = signal(false);

  buscar(filtros: Record<string, string>): void {
    this.filtros = { ...filtros };
    this.pagina.set(0);
    this.total.set(0);
    this.filas.set([]);
    this.cargado.set(false);
    this.cambiar(0);
  }

  cambiar(pagina: number): void {
    this.peticion?.unsubscribe();
    this.cargando.set(true);
    this.error.set(false);
    this.peticion = this.http.get<Respuesta<T>>('/api/interacciones/pagina', {
      params: { ...this.filtros, pagina, tamano: this.tamano },
    }).pipe(takeUntilDestroyed(this.destruccion)).subscribe({
      next: (datos) => {
        const ultima = Math.max(0, Math.ceil(datos.total / this.tamano) - 1);
        if (datos.total > 0 && pagina > ultima) {
          this.cambiar(ultima);
          return;
        }
        this.filas.set(datos.filas);
        this.total.set(datos.total);
        this.pagina.set(Math.min(pagina, ultima));
        this.cargado.set(true);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }
}
