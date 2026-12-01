import { Component, input } from '@angular/core';

export interface DatosTablaReporte {
  agrupacion: string;
  columnas: string[];
  filas: { grupo: string; valores: number[] }[];
}

@Component({
  selector: 'app-tabla-de-reporte',
  template: `
    @if (datos().filas.length) {
      <div class="tabla tabla-del-reporte" tabindex="0" role="region" [attr.aria-label]="etiqueta()">
        <table [attr.aria-label]="etiqueta()">
          <thead>
            <tr>
              <th scope="col">{{ datos().agrupacion }}</th>
              @for (columna of datos().columnas; track columna) {
                <th scope="col">{{ columna }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (fila of datos().filas; track fila.grupo) {
              <tr>
                <th scope="row">{{ fila.grupo }}</th>
                @for (valor of fila.valores; track $index) {
                  <td>{{ formato.format(valor) }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @else {
      <p class="sin-resultados">El reporte no tiene cifras disponibles.</p>
    }
  `,
})
export class TablaDeReporte {
  readonly datos = input.required<DatosTablaReporte>();
  readonly etiqueta = input.required<string>();
  protected readonly formato = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });
}
