import { HttpClient } from '@angular/common/http';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { PaginacionLocal } from '../compartido/paginacion';
import { Paginador } from '../compartido/paginador';
import { CirculoDelMapa, DibujanteDeMapa } from './dibujante-de-mapa';

interface PaisEnMapa {
  pais: string;
  interacciones: number;
  aliados: number;
  latitud: number;
  longitud: number;
}

interface DatosDelMapa {
  paises: PaisEnMapa[];
  interaccionesSinUbicar: number;
}

const cantidad = (n: number, singular: string, plural: string) => `${n} ${n === 1 ? singular : plural}`;

/** Un círculo por país: el radio crece con la raíz de las interacciones, para que un país con 8 no tape a uno con 1. */
const circulo = (p: PaisEnMapa): CirculoDelMapa => ({
  latitud: p.latitud,
  longitud: p.longitud,
  radio: 6 + 4 * Math.sqrt(p.interacciones),
  texto: `${p.pais}: ${cantidad(p.interacciones, 'interacción', 'interacciones')}, ${cantidad(p.aliados, 'aliado', 'aliados')}`,
});

@Component({
  selector: 'app-mapa',
  imports: [Paginador],
  templateUrl: './mapa.html',
})
export class Mapa {
  private readonly http = inject(HttpClient);
  private readonly dibujante = inject(DibujanteDeMapa);
  private readonly contenedor = viewChild<ElementRef<HTMLElement>>('mapa');
  private readonly datos = signal<DatosDelMapa | null>(null);

  protected readonly paginacion = new PaginacionLocal(computed(() => this.datos()?.paises ?? []));

  protected readonly nota = computed(() => {
    const n = this.datos()?.interaccionesSinUbicar ?? 0;
    if (n === 0) {
      return '';
    }
    return n === 1
      ? '1 interacción con organismos sin país no aparece en el mapa'
      : `${n} interacciones con organismos sin país no aparecen en el mapa`;
  });

  constructor() {
    this.http.get<DatosDelMapa>('/api/mapa').subscribe((datos) => this.datos.set(datos));
    // Se dibuja cuando ya están los datos y el recuadro del mapa existe en la pantalla.
    effect(() => {
      const contenedor = this.contenedor();
      const datos = this.datos();
      if (contenedor && datos) {
        void this.dibujante.dibujar(contenedor.nativeElement, datos.paises.map(circulo));
      }
    });
  }
}
