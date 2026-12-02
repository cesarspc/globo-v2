import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, ParamMap, Router, RouterLink } from '@angular/router';
import { Grafica } from '../graficas/dibujante-de-graficas';
import { Sesion } from '../interno/sesion';
import { GraficaDeReporte } from './grafica-de-reporte';

interface Opcion {
  clave: string;
  etiqueta: string;
}

interface Opciones {
  agrupaciones: Opcion[];
  medidas: Opcion[];
  anios: number[];
  estados: string[];
  entidades: string[];
  paises: string[];
  graficas: Opcion[];
}

interface Reporte {
  agrupacion: string;
  cruce: string | null;
  medida: string;
  /** Sin cruce, una sola columna (la medida); con cruce, una por cada valor de la segunda característica. */
  columnas: string[];
  filas: { grupo: string; valores: number[] }[];
  grafica: Grafica['tipo'];
  graficasDisponibles: string[];
  avisoGrafica: string | null;
}

/** Lo que se puede elegir. Es lo mismo que va en la dirección de la página, para poder compartir el reporte. */
const ELECCIONES = ['agrupacion', 'cruce', 'medida', 'anio', 'estado', 'entidad', 'pais', 'grafica'] as const;
type Eleccion = Record<(typeof ELECCIONES)[number], string>;

const POR_DEFECTO: Eleccion = { agrupacion: 'anio', cruce: '', medida: 'interacciones', anio: '', estado: '', entidad: '', pais: '', grafica: '' };
const numeros = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 });

/**
 * La persona arma su reporte: elige por qué agrupar las interacciones, si las cruza con una segunda característica
 * (por ejemplo, la administración), qué medir y qué filtros aplicar. Ve el resultado en una tabla y una gráfica,
 * lo descarga en CSV o JSON, y la dirección de la página guarda lo elegido para abrirlo igual desde un enlace.
 */
@Component({
  selector: 'app-reportes',
  imports: [MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink, GraficaDeReporte],
  templateUrl: './reportes.html',
})
export class Reportes {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  protected readonly sesion = inject(Sesion);

  protected readonly opciones = signal<Opciones | null>(null);
  protected readonly reporte = signal<Reporte | null>(null);
  protected readonly error = signal(false);
  /** Las categorías para publicar; solo se piden con la sesión iniciada. */
  protected readonly categorias = signal<string[]>([]);
  protected readonly publicado = signal(false);
  /** Los motivos por los que el servidor no publicó el reporte. */
  protected readonly erroresPublicacion = signal<string[]>([]);
  protected readonly eleccion = signal<Eleccion>(this.eleccionDelEnlace(this.ruta.snapshot.queryParamMap));

  /** Para cruzar se puede elegir cualquier característica menos la de la agrupación. */
  protected readonly cruces = computed(() =>
    (this.opciones()?.agrupaciones ?? []).filter((o) => o.clave !== this.eleccion().agrupacion),
  );

  /** Los parámetros del reporte elegido: los mismos para verlo, descargarlo y compartirlo. */
  private readonly parametros = computed(() => {
    let parametros = new HttpParams();
    for (const clave of ELECCIONES) {
      const valor = this.eleccion()[clave];
      if (valor) parametros = parametros.set(clave, valor);
    }
    return parametros;
  });

  protected readonly descargaCsv = computed(() => `/api/reportes?${this.parametros().set('formato', 'csv')}`);
  protected readonly descargaJson = computed(() => `/api/reportes?${this.parametros().set('formato', 'json')}`);

  protected readonly tituloGrafica = computed(() => {
    const r = this.reporte();
    return r ? `${r.medida} por ${r.agrupacion.toLowerCase()}${r.cruce ? ` y ${r.cruce.toLowerCase()}` : ''}` : '';
  });

  constructor() {
    this.ruta.queryParamMap.pipe(takeUntilDestroyed()).subscribe((enlace) => {
      const nueva = this.eleccionDelEnlace(enlace);
      if (ELECCIONES.some((clave) => nueva[clave] !== this.eleccion()[clave])) {
        this.eleccion.set(nueva);
      }
    });
    this.http.get<Opciones>('/api/reportes/opciones').subscribe({
      next: (opciones) => this.opciones.set(opciones),
      error: () => this.error.set(true),
    });
    effect(() => {
      if (this.sesion.nombre()) {
        this.http.get<string[]>('/api/reportes-publicados/categorias')
          .subscribe((categorias) => this.categorias.set(categorias));
      }
    });
    effect((alCambiar) => {
      const parametros = this.parametros();
      const peticion = this.http.get<Reporte>('/api/reportes', { params: parametros }).subscribe({
        next: (reporte) => {
          this.error.set(false);
          this.reporte.set(reporte);
        },
        error: () => this.error.set(true),
      });
      // Si la persona cambia de opción antes de que llegue la respuesta, esa respuesta ya no sirve.
      alCambiar(() => peticion.unsubscribe());
    });
  }

  protected elegir(clave: keyof Eleccion, valor: string): void {
    this.eleccion.update((actual) => {
      const nueva = { ...actual, [clave]: valor };
      // No se cruza una característica consigo misma.
      if (clave === 'agrupacion' && nueva.cruce === valor) nueva.cruce = '';
      return nueva;
    });
    const parametros = this.parametros();
    void this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams: Object.fromEntries(parametros.keys().map((k) => [k, parametros.get(k)])),
      replaceUrl: true,
    });
  }

  /** Publica el reporte que está elegido en la página, con su título, categoría y descripción. */
  protected publicar(evento: Event, titulo: string, categoria: string, descripcion: string): void {
    evento.preventDefault();
    const reporte: Record<string, string | number> = {};
    for (const clave of ELECCIONES) {
      const valor = this.eleccion()[clave];
      if (valor) reporte[clave] = clave === 'anio' ? Number(valor) : valor;
    }
    this.http.post('/api/interno/reportes-publicados', { titulo, categoria, descripcion, reporte })
      .subscribe({
        next: () => this.publicado.set(true),
        error: (respuesta: HttpErrorResponse) => this.erroresPublicacion.set(respuesta.error?.errores ?? []),
      });
  }

  protected formatear(valor: number): string {
    return numeros.format(valor);
  }

  private eleccionDelEnlace(enlace: ParamMap): Eleccion {
    const eleccion = { ...POR_DEFECTO };
    for (const clave of ELECCIONES) {
      const valor = enlace.get(clave);
      if (valor) eleccion[clave] = valor;
    }
    return eleccion;
  }
}
