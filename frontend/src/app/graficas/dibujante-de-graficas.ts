import { Injectable } from '@angular/core';
import type { Chart } from 'chart.js';

export interface Grafica {
  titulo: string;
  tipo: 'barras' | 'barras-horizontales' | 'rosca' | 'lineas';
  etiquetas: string[];
  valores: number[];
  /** Un color por categoría. */
  colores: string[];
  /** Qué miden los valores; por defecto, interacciones. */
  serie?: string;
  animar?: boolean;
  leyendaExterna?: boolean;
  /** Varias series (barras agrupadas, con leyenda). Si están, reemplazan a valores y colores. */
  series?: { nombre: string; valores: number[]; color: string }[];
}

/**
 * Dibuja las gráficas con Chart.js. Está aparte para que las pruebas le pongan uno falso, porque el entorno de
 * pruebas no dibuja gráficas. Chart.js se carga la primera vez que se dibuja.
 */
@Injectable({ providedIn: 'root' })
export class DibujanteDeGraficas {
  private readonly dibujadas = new Map<HTMLCanvasElement, Chart>();
  private readonly pendientes = new WeakMap<HTMLCanvasElement, symbol>();

  async dibujar(lienzo: HTMLCanvasElement, grafica: Grafica): Promise<void> {
    this.liberar(lienzo);
    const solicitud = Symbol();
    this.pendientes.set(lienzo, solicitud);
    const { Chart, registerables } = await import('chart.js');
    if (this.pendientes.get(lienzo) !== solicitud) return;
    this.pendientes.delete(lienzo);
    Chart.register(...registerables);

    const rosca = grafica.tipo === 'rosca';
    const lineas = grafica.tipo === 'lineas';
    this.dibujadas.set(
      lienzo,
      new Chart(lienzo, {
        type: rosca ? 'doughnut' : lineas ? 'line' : 'bar',
        data: {
          labels: grafica.etiquetas,
          datasets: grafica.series
            ? grafica.series.map((s) => ({ label: s.nombre, data: s.valores, backgroundColor: s.color, borderColor: s.color }))
            : [{ label: grafica.serie ?? 'Interacciones', data: grafica.valores,
                backgroundColor: grafica.colores, borderColor: lineas ? grafica.colores[0] : undefined }],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          animation: grafica.animar === false ? false : undefined,
          indexAxis: grafica.tipo === 'barras-horizontales' ? 'y' : 'x',
          plugins: { legend: { display: !grafica.leyendaExterna && (rosca || !!grafica.series), position: 'bottom' } },
          scales: rosca ? {} : { x: { beginAtZero: true, ticks: { precision: 0 } }, y: { beginAtZero: true, ticks: { precision: 0 } } },
        },
      }),
    );
  }

  liberar(lienzo: HTMLCanvasElement): void {
    this.pendientes.delete(lienzo);
    this.dibujadas.get(lienzo)?.destroy();
    this.dibujadas.delete(lienzo);
  }
}
