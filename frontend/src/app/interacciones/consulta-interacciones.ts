import { Component } from '@angular/core';
import { ListaInteracciones } from './lista-interacciones';

@Component({
  selector: 'app-consulta-interacciones',
  imports: [ListaInteracciones],
  template: `
    <main class="contenido">
      <h1 class="titulo-seccion">Interacciones internacionales</h1>
      <app-lista-interacciones />
    </main>
  `,
})
export class ConsultaInteracciones {}
