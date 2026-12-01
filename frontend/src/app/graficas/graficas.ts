import { HttpClient } from '@angular/common/http';
import { Component, ElementRef, computed, effect, inject, signal, viewChildren } from '@angular/core';
import { DibujanteDeGraficas, Grafica } from './dibujante-de-graficas';

interface DatosDeGraficas {
  porAnio: { anio: number; interacciones: number }[];
  porEstado: { estado: string; interacciones: number }[];
  porTipoColaboracion: { tipoColaboracion: string; interacciones: number }[];
}

interface GraficaConTabla extends Grafica {
  columna: string;
}

const NARANJA = '#f05a28';
// Los mismos colores de texto de las etiquetas de estado de la lista.
const COLORES_ESTADO: Record<string, string> = {
  VIGENTE: '#146c3b',
  TERMINADO: '#4a5160',
  'NO ACEPTADO': '#a4161a',
};
const COLOR_PROPUESTA = '#8a5a00';

function colorDeEstado(estado: string): string {
  if (COLORES_ESTADO[estado]) {
    return COLORES_ESTADO[estado];
  }
  return estado.startsWith('PROPUESTA') ? COLOR_PROPUESTA : NARANJA;
}

@Component({
  selector: 'app-graficas',
  templateUrl: './graficas.html',
})
export class Graficas {
  private readonly http = inject(HttpClient);
  private readonly dibujante = inject(DibujanteDeGraficas);
  private readonly lienzos = viewChildren<ElementRef<HTMLCanvasElement>>('lienzo');
  private readonly datos = signal<DatosDeGraficas | null>(null);

  protected readonly graficas = computed<GraficaConTabla[]>(() => {
    const d = this.datos();
    if (!d) {
      return [];
    }
    return [
      {
        titulo: 'Interacciones por año de inicio',
        columna: 'Año',
        tipo: 'barras',
        etiquetas: d.porAnio.map((f) => String(f.anio)),
        valores: d.porAnio.map((f) => f.interacciones),
        colores: d.porAnio.map(() => NARANJA),
      },
      {
        titulo: 'Interacciones por estado',
        columna: 'Estado',
        tipo: 'rosca',
        etiquetas: d.porEstado.map((f) => f.estado),
        valores: d.porEstado.map((f) => f.interacciones),
        colores: d.porEstado.map((f) => colorDeEstado(f.estado)),
      },
      {
        titulo: 'Interacciones por tipo de colaboración',
        columna: 'Tipo de colaboración',
        tipo: 'barras-horizontales',
        etiquetas: d.porTipoColaboracion.map((f) => f.tipoColaboracion),
        valores: d.porTipoColaboracion.map((f) => f.interacciones),
        colores: d.porTipoColaboracion.map(() => NARANJA),
      },
    ];
  });

  constructor() {
    this.http.get<DatosDeGraficas>('/api/graficas').subscribe((datos) => this.datos.set(datos));
    // Se dibuja cuando ya están los datos y los lienzos existen en la pantalla.
    effect(() => {
      const lienzos = this.lienzos();
      const graficas = this.graficas();
      if (graficas.length > 0 && lienzos.length === graficas.length) {
        graficas.forEach((g, i) => void this.dibujante.dibujar(lienzos[i].nativeElement, g));
      }
    });
  }
}
