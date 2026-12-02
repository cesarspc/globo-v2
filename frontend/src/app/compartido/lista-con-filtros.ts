import { HttpClient } from '@angular/common/http';
import { inject, signal } from '@angular/core';

/** Valores sin repetir y ordenados, para las opciones de un filtro. */
export const unicosOrdenados = (valores: string[]): string[] =>
  [...new Set(valores)].sort((a, b) => a.localeCompare(b));

/**
 * Lista pública que se vuelve a pedir al servidor cada vez que se elige un filtro o se busca un texto.
 * Cada pantalla indica su dirección, llama a `iniciar()` desde su constructor y calcula las opciones de sus filtros.
 */
export abstract class ListaConFiltros<T> {
  private readonly http = inject(HttpClient);
  private readonly filtros: Record<string, string> = {};
  private ultimaPeticion = 0;

  protected readonly filas = signal<T[]>([]);
  /** Verdadero cuando el servidor ya respondió a la última petición; sirve para no mostrar "sin resultados" mientras carga. */
  protected readonly cargado = signal(false);

  protected constructor(private readonly url: string) {}

  /** Pide la lista por primera vez, sin filtros. */
  protected iniciar(textoInicial = ''): void {
    this.cargar(true, textoInicial);
  }

  protected buscar(evento: Event, texto: string): void {
    evento.preventDefault();
    this.filtrar('texto', texto.trim());
  }

  protected filtrar(filtro: string, valor: string): void {
    if (valor) {
      this.filtros[filtro] = valor;
    } else {
      delete this.filtros[filtro];
    }
    this.cargar(false);
  }

  /** Recibe la primera lista (sin filtros) para calcular las opciones de los filtros a partir de sus datos. */
  protected abstract calcularOpciones(datos: T[]): void;

  private cargar(esCargaInicial: boolean, textoInicial = ''): void {
    const peticion = ++this.ultimaPeticion;
    this.cargado.set(false);
    this.http.get<T[]>(this.url, { params: this.filtros }).subscribe((datos) => {
      if (esCargaInicial) {
        this.calcularOpciones(datos);
      }
      if (peticion !== this.ultimaPeticion) return;
      if (esCargaInicial && textoInicial) {
        this.filtrar('texto', textoInicial);
        return;
      }
      this.filas.set(datos);
      this.cargado.set(true);
    });
  }
}
