import { Component, computed, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ControlDePaginas } from './paginacion';

@Component({
  selector: 'app-paginador',
  imports: [MatButtonModule],
  template: `
    @if (control().total() > control().tamano) {
      <nav [attr.aria-label]="etiqueta()">
        <p aria-live="polite">{{ rango() }}</p>
        <div class="botones">
          <button mat-stroked-button type="button" (click)="ir(-1)"
            [attr.aria-disabled]="control().pagina() === 0 || control().cargando?.() ? 'true' : null">
            Anterior
          </button>
          <button mat-stroked-button type="button" (click)="ir(1)"
            [attr.aria-disabled]="fin() === control().total() || control().cargando?.() ? 'true' : null">
            Siguiente
          </button>
        </div>
      </nav>
    }
  `,
  styles: `
    nav { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px 16px; margin-block: 12px; }
    p { margin: 0; color: var(--gris-texto); font-size: .875rem; font-variant-numeric: tabular-nums; }
    .botones { display: flex; flex-wrap: wrap; gap: 8px; }
    button { min-height: 44px; }
    button[aria-disabled='true'] { opacity: .55; cursor: default; }
  `,
})
export class Paginador {
  readonly control = input.required<ControlDePaginas>();
  readonly etiqueta = input('Paginación de resultados');
  private readonly formato = new Intl.NumberFormat('es-CO');
  private readonly inicio = computed(() => this.control().pagina() * this.control().tamano + 1);
  protected readonly fin = computed(() => Math.min(this.inicio() + this.control().tamano - 1, this.control().total()));
  protected readonly rango = computed(() =>
    `${this.formato.format(this.inicio())}–${this.formato.format(this.fin())} de ${this.formato.format(this.control().total())}`);

  protected ir(direccion: number): void {
    const control = this.control();
    const siguiente = control.pagina() + direccion;
    if (!control.cargando?.() && siguiente >= 0 && siguiente * control.tamano < control.total()) {
      control.cambiar(siguiente);
    }
  }
}
