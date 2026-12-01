import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DibujanteDeGraficas, Grafica } from '../graficas/dibujante-de-graficas';
import { Sesion } from '../interno/sesion';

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
}

interface Reporte {
  agrupacion: string;
  cruce: string | null;
  medida: string;
  /** Sin cruce, una sola columna (la medida); con cruce, una por cada valor de la segunda característica. */
  columnas: string[];
  filas: { grupo: string; valores: number[] }[];
}

/** Lo que se puede elegir. Es lo mismo que va en la dirección de la página, para poder compartir el reporte. */
const ELECCIONES = ['agrupacion', 'cruce', 'medida', 'anio', 'estado', 'entidad', 'pais'] as const;
type Eleccion = Record<(typeof ELECCIONES)[number], string>;

const POR_DEFECTO: Eleccion = { agrupacion: 'anio', cruce: '', medida: 'interacciones', anio: '', estado: '', entidad: '', pais: '' };
const CRONOLOGICAS = ['anio', 'administracion'];
const NARANJA = '#f05a28';
// Colores de las series al cruzar: la marca primero y luego tonos que se distinguen entre sí.
const PALETA = ['#f05a28', '#4a5160', '#146c3b', '#a83519', '#8a5a00', '#1f5f99', '#a4161a', '#7a5195'];
const ALTO_POR_BARRA = 28;
const ALTO_MINIMO = 280;
const ALTO_MAXIMO = 2400;
const numeros = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 });

/**
 * La persona arma su reporte: elige por qué agrupar las interacciones, si las cruza con una segunda característica
 * (por ejemplo, la administración), qué medir y qué filtros aplicar. Ve el resultado en una tabla y una gráfica,
 * lo descarga en CSV o JSON, y la dirección de la página guarda lo elegido para abrirlo igual desde un enlace.
 */
@Component({
  selector: 'app-reportes',
  imports: [MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './reportes.html',
})
export class Reportes {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  private readonly dibujante = inject(DibujanteDeGraficas);
  protected readonly sesion = inject(Sesion);
  private readonly lienzo = viewChild<ElementRef<HTMLCanvasElement>>('lienzo');

  protected readonly opciones = signal<Opciones | null>(null);
  protected readonly reporte = signal<Reporte | null>(null);
  protected readonly error = signal(false);
  /** Las categorías para publicar; solo se piden con la sesión iniciada. */
  protected readonly categorias = signal<string[]>([]);
  protected readonly publicado = signal(false);
  /** Los motivos por los que el servidor no publicó el reporte. */
  protected readonly erroresPublicacion = signal<string[]>([]);
  protected readonly eleccion = signal<Eleccion>(this.eleccionDelEnlace());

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

  protected readonly grafica = computed<Grafica | null>(() => {
    const r = this.reporte();
    if (!r || r.filas.length === 0) return null;
    const base = {
      tipo: CRONOLOGICAS.includes(this.eleccion().agrupacion) ? ('barras' as const) : ('barras-horizontales' as const),
      etiquetas: r.filas.map((f) => f.grupo),
      serie: r.medida,
    };
    if (r.cruce) {
      return {
        ...base,
        titulo: `${r.medida} por ${r.agrupacion.toLowerCase()} y ${r.cruce.toLowerCase()}`,
        valores: [],
        colores: [],
        series: r.columnas.map((nombre, j) => ({
          nombre,
          valores: r.filas.map((f) => f.valores[j]),
          color: PALETA[j % PALETA.length],
        })),
      };
    }
    return {
      ...base,
      titulo: `${r.medida} por ${r.agrupacion.toLowerCase()}`,
      valores: r.filas.map((f) => f.valores[0]),
      colores: r.filas.map(() => NARANJA),
    };
  });

  /** Las barras horizontales necesitan más alto cuando hay muchos grupos o series, para que se lean todas. */
  protected readonly altoGrafica = computed(() => {
    const g = this.grafica();
    if (!g || g.tipo !== 'barras-horizontales') return ALTO_MINIMO;
    const barrasPorGrupo = Math.min(g.series?.length ?? 1, 4);
    return Math.min(ALTO_MAXIMO, Math.max(ALTO_MINIMO, g.etiquetas.length * ALTO_POR_BARRA * barrasPorGrupo));
  });

  constructor() {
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
    let primeraVez = true;
    effect((alCambiar) => {
      const parametros = this.parametros();
      // Cuando la persona elige algo, la dirección queda con lo elegido, para compartir el reporte o volver a él.
      // Al abrir la página se deja la dirección como llegó.
      if (!primeraVez) {
        void this.router.navigate([], {
          relativeTo: this.ruta,
          queryParams: Object.fromEntries(parametros.keys().map((k) => [k, parametros.get(k)])),
          replaceUrl: true,
        });
      }
      primeraVez = false;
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
    effect(() => {
      const lienzo = this.lienzo();
      const grafica = this.grafica();
      if (lienzo && grafica) void this.dibujante.dibujar(lienzo.nativeElement, grafica);
    });
  }

  protected elegir(clave: keyof Eleccion, valor: string): void {
    this.eleccion.update((actual) => {
      const nueva = { ...actual, [clave]: valor };
      // No se cruza una característica consigo misma.
      if (clave === 'agrupacion' && nueva.cruce === valor) nueva.cruce = '';
      return nueva;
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

  private eleccionDelEnlace(): Eleccion {
    const enlace = this.ruta.snapshot.queryParamMap;
    const eleccion = { ...POR_DEFECTO };
    for (const clave of ELECCIONES) {
      const valor = enlace.get(clave);
      if (valor) eleccion[clave] = valor;
    }
    return eleccion;
  }
}
