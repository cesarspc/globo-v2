import { Injectable } from '@angular/core';
import type { Chart } from 'chart.js';

export interface Grafica {
  titulo: string;
  tipo: 'barras' | 'barras-horizontales' | 'rosca';
  etiquetas: string[];
  valores: number[];
  /** Un color por categoría. */
  colores: string[];
  /** Qué miden los valores; por defecto, interacciones. */
  serie?: string;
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

  async dibujar(lienzo: HTMLCanvasElement, grafica: Grafica): Promise<void> {
    const { Chart, registerables } = await import('chart.js');
    Chart.register(...registerables);
    this.liberar(lienzo);

    const rosca = grafica.tipo === 'rosca';
    this.dibujadas.set(
      lienzo,
      new Chart(lienzo, {
        type: rosca ? 'doughnut' : 'bar',
        data: {
          labels: grafica.etiquetas,
          datasets: grafica.series
            ? grafica.series.map((s) => ({ label: s.nombre, data: s.valores, backgroundColor: s.color }))
            : [{ label: grafica.serie ?? 'Interacciones', data: grafica.valores, backgroundColor: grafica.colores }],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          indexAxis: grafica.tipo === 'barras-horizontales' ? 'y' : 'x',
          plugins: { legend: { display: rosca || !!grafica.series, position: 'bottom' } },
          scales: rosca ? {} : { x: { beginAtZero: true, ticks: { precision: 0 } }, y: { beginAtZero: true, ticks: { precision: 0 } } },
        },
      }),
    );
  }

  liberar(lienzo: HTMLCanvasElement): void {
    this.dibujadas.get(lienzo)?.destroy();
    this.dibujadas.delete(lienzo);
  }
}
