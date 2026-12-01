import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { DibujanteDeGraficas, Grafica } from '../graficas/dibujante-de-graficas';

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
  medida: string;
  filas: { grupo: string; valor: number }[];
}

const NARANJA = '#f05a28';
const ALTO_POR_BARRA = 28;
const ALTO_MINIMO = 280;
const numeros = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 });

/**
 * El ciudadano arma su reporte: elige por qué agrupar las interacciones, qué medir y qué filtros aplicar. Ve el
 * resultado en una tabla y una gráfica, y descarga esos mismos datos en CSV o JSON.
 */
@Component({
  selector: 'app-reportes',
  imports: [MatFormFieldModule, MatInputModule],
  templateUrl: './reportes.html',
})
export class Reportes {
  private readonly http = inject(HttpClient);
  private readonly dibujante = inject(DibujanteDeGraficas);
  private readonly lienzo = viewChild<ElementRef<HTMLCanvasElement>>('lienzo');

  protected readonly opciones = signal<Opciones | null>(null);
  protected readonly reporte = signal<Reporte | null>(null);
  protected readonly error = signal(false);
  private readonly eleccion = signal<Record<string, string>>({ agrupacion: 'anio', medida: 'interacciones' });

  /** Los parámetros del reporte elegido: los mismos para verlo y para descargarlo. */
  private readonly parametros = computed(() => {
    let parametros = new HttpParams();
    for (const [clave, valor] of Object.entries(this.eleccion())) {
      if (valor) parametros = parametros.set(clave, valor);
    }
    return parametros;
  });

  protected readonly descargaCsv = computed(() => `/api/reportes?${this.parametros().set('formato', 'csv')}`);
  protected readonly descargaJson = computed(() => `/api/reportes?${this.parametros().set('formato', 'json')}`);

  protected readonly grafica = computed<Grafica | null>(() => {
    const r = this.reporte();
    if (!r || r.filas.length === 0) return null;
    return {
      titulo: `${r.medida} por ${r.agrupacion.toLowerCase()}`,
      tipo: this.eleccion()['agrupacion'] === 'anio' ? 'barras' : 'barras-horizontales',
      etiquetas: r.filas.map((f) => f.grupo),
      valores: r.filas.map((f) => f.valor),
      colores: r.filas.map(() => NARANJA),
      serie: r.medida,
    };
  });

  /** Las barras horizontales necesitan más alto cuando hay muchos grupos, para que se lean todas las etiquetas. */
  protected readonly altoGrafica = computed(() => {
    const g = this.grafica();
    if (!g || g.tipo !== 'barras-horizontales') return ALTO_MINIMO;
    return Math.max(ALTO_MINIMO, g.etiquetas.length * ALTO_POR_BARRA);
  });

  constructor() {
    this.http.get<Opciones>('/api/reportes/opciones').subscribe({
      next: (opciones) => this.opciones.set(opciones),
      error: () => this.error.set(true),
    });
    effect(() => {
      this.http.get<Reporte>('/api/reportes', { params: this.parametros() }).subscribe({
        next: (reporte) => {
          this.error.set(false);
          this.reporte.set(reporte);
        },
        error: () => this.error.set(true),
      });
    });
    effect(() => {
      const lienzo = this.lienzo();
      const grafica = this.grafica();
      if (lienzo && grafica) void this.dibujante.dibujar(lienzo.nativeElement, grafica);
    });
  }

  protected elegir(clave: string, valor: string): void {
    this.eleccion.update((actual) => ({ ...actual, [clave]: valor }));
  }

  protected formatear(valor: number): string {
    return numeros.format(valor);
  }
}
