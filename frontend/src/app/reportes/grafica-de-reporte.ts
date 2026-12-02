import { Component, ElementRef, computed, effect, inject, input, viewChild } from '@angular/core';
import { DibujanteDeGraficas, Grafica } from '../graficas/dibujante-de-graficas';
import { DatosTablaReporte } from './tabla-de-reporte';

const PALETA = ['#f05a28', '#4a5160', '#146c3b', '#a83519', '#8a5a00', '#1f5f99', '#a4161a', '#7a5195'];

@Component({
  selector: 'app-grafica-de-reporte',
  template: `
    @if (grafica(); as g) {
      <div class="lienzo-grafica" [style.height.px]="alto()">
        <canvas #lienzo role="img" [attr.aria-label]="g.titulo + '. Las cifras están en la tabla.'"></canvas>
      </div>
      @if (g.tipo === 'rosca') {
        <ul class="leyenda-rosca" aria-label="Categorías de la gráfica">
          @for (etiqueta of g.etiquetas; track etiqueta; let i = $index) {
            <li><span [style.background-color]="g.colores[i]" aria-hidden="true"></span>{{ etiqueta }}</li>
          }
        </ul>
      }
      @if (g.tipo === 'lineas' && g.etiquetas.length !== datos().filas.length) {
        <p class="aviso-grafica-reporte">La tabla incluye los registros sin fecha o periodo asignado.</p>
      }
    }
  `,
  styles: `
    :host { display: block; min-width: 0; }
    .leyenda-rosca {
      display: flex;
      flex-wrap: wrap;
      justify-content: center;
      gap: 6px 16px;
      list-style: none;
      margin: 12px 0;
      padding: 0;
      color: var(--gris-texto);
      font-size: 0.8rem;
    }
    .leyenda-rosca li { display: flex; align-items: baseline; gap: 7px; overflow-wrap: anywhere; }
    .leyenda-rosca span { flex: 0 0 10px; height: 10px; border-radius: 2px; }
  `,
})
export class GraficaDeReporte {
  readonly datos = input.required<DatosTablaReporte>();
  readonly tipo = input.required<Grafica['tipo']>();
  readonly titulo = input.required<string>();
  readonly medida = input.required<string>();
  readonly compacta = input(false);
  private readonly lienzo = viewChild<ElementRef<HTMLCanvasElement>>('lienzo');
  private readonly dibujante = inject(DibujanteDeGraficas);

  protected readonly grafica = computed<Grafica | null>(() => {
    const { columnas, filas } = this.datos();
    const tipo = this.tipo();
    const visibles = tipo === 'lineas' ? filas.filter((fila) => fila.grupo !== 'Sin dato') : filas;
    if (!visibles.length || !columnas.length) return null;
    return {
      tipo,
      titulo: this.titulo(),
      etiquetas: visibles.map((fila) => fila.grupo),
      serie: this.medida(),
      animar: false,
      leyendaExterna: tipo === 'rosca',
      valores: visibles.map((fila) => fila.valores[0]),
      colores: visibles.map((_, i) => PALETA[tipo === 'rosca' ? i % PALETA.length : 0]),
      series: columnas.length > 1 || columnas[0] !== this.medida() ? columnas.map((nombre, i) => ({
        nombre,
        valores: visibles.map((fila) => fila.valores[i]),
        color: PALETA[i % PALETA.length],
      })) : undefined,
    };
  });

  protected readonly alto = computed(() => {
    const g = this.grafica();
    const minimo = this.compacta() ? 200 : 280;
    if (!g || g.tipo !== 'barras-horizontales') return minimo;
    const barras = g.etiquetas.length * Math.min(g.series?.length ?? 1, 4);
    return Math.min(this.compacta() ? 340 : 2400, Math.max(minimo, barras * 28));
  });

  constructor() {
    effect((alCambiar) => {
      const lona = this.lienzo()?.nativeElement;
      const grafica = this.grafica();
      if (lona && grafica) {
        void this.dibujante.dibujar(lona, grafica);
        alCambiar(() => this.dibujante.liberar(lona));
      }
    });
  }
}
