import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Graficas } from '../graficas/graficas';

interface Indicadores {
  totalInteracciones: number;
  interaccionesVigentes: number;
  aliados: number;
  entidades: number;
  recursosMovilizados: number;
}

const numero = (valor: number) => valor.toLocaleString('es-CO', { maximumFractionDigits: 2 });

@Component({
  selector: 'app-resumen',
  imports: [Graficas],
  templateUrl: './resumen.html',
})
export class Resumen {
  private readonly http = inject(HttpClient);
  private readonly indicadores = signal<Indicadores | null>(null);

  protected readonly tarjetas = computed(() => {
    const i = this.indicadores();
    if (!i) {
      return [];
    }
    return [
      { titulo: 'Total de interacciones', valor: numero(i.totalInteracciones) },
      { titulo: 'Interacciones vigentes', valor: numero(i.interaccionesVigentes) },
      { titulo: 'Aliados', valor: numero(i.aliados) },
      { titulo: 'Entidades', valor: numero(i.entidades) },
      { titulo: 'Recursos movilizados (COP)', valor: numero(i.recursosMovilizados) },
    ];
  });

  constructor() {
    this.http.get<Indicadores>('/api/indicadores').subscribe((datos) => this.indicadores.set(datos));
  }
}
