import { Injectable } from '@angular/core';
import type { LayerGroup, Map as MapaLeaflet } from 'leaflet';

export interface CirculoDelMapa {
  latitud: number;
  longitud: number;
  /** Radio en píxeles: crece con el número de interacciones. */
  radio: number;
  /** Lo que se ve al tocar el círculo o pasar el cursor. */
  texto: string;
}

type Leaflet = typeof import('leaflet');

/**
 * Dibuja el mapa con Leaflet. Está aparte para que las pruebas le pongan uno falso, porque el entorno de pruebas
 * no dibuja mapas. Leaflet se carga la primera vez que se dibuja, no al abrir el portal.
 */
@Injectable({ providedIn: 'root' })
export class DibujanteDeMapa {
  private contenedorActual?: HTMLElement;
  private mapa?: MapaLeaflet;
  private capa?: LayerGroup;

  async dibujar(contenedor: HTMLElement, circulos: CirculoDelMapa[]): Promise<void> {
    const modulo = await import('leaflet');
    const L = ((modulo as { default?: Leaflet }).default ?? modulo) as Leaflet;

    // Si la pantalla se volvió a abrir, el contenedor es otro y el mapa anterior ya no sirve.
    if (this.contenedorActual !== contenedor) {
      this.mapa?.remove();
      this.contenedorActual = contenedor;
      this.mapa = L.map(contenedor, { worldCopyJump: true }).setView([20, 0], 2);
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 6,
        attribution: '© colaboradores de <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      }).addTo(this.mapa);
      this.capa = L.layerGroup().addTo(this.mapa);
    }

    this.capa!.clearLayers();
    for (const c of circulos) {
      L.circleMarker([c.latitud, c.longitud], {
        radius: c.radio,
        color: '#d9441a',
        fillColor: '#f05a28',
        fillOpacity: 0.6,
      })
        .bindTooltip(c.texto)
        .bindPopup(c.texto)
        .addTo(this.capa!);
    }
  }
}
