import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ListaInteracciones } from './interacciones/lista-interacciones';

@Component({
  selector: 'app-portal-publico',
  imports: [ListaInteracciones, RouterLink],
  templateUrl: './portal-publico.html',
})
export class PortalPublico {}
