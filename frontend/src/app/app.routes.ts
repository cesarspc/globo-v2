import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { ListaAliados } from './aliados/lista-aliados';
import { ListaEntidades } from './entidades/lista-entidades';
import { AreaInterna } from './interno/area-interna';
import { InicioSesion } from './interno/inicio-sesion';
import { RegistrarInteraccion } from './interno/registrar-interaccion';
import { Sesion } from './interno/sesion';
import { Mapa } from './mapa/mapa';
import { MisConvenios } from './mis-convenios/mis-convenios';
import { Temas } from './temas/temas';
import { PortalPublico } from './portal-publico';
import { Resumen } from './resumen/resumen';

const exigirSesion: CanActivateFn = () =>
  inject(Sesion).nombre() !== null || inject(Router).createUrlTree(['/login']);

export const routes: Routes = [
  { path: '', component: PortalPublico },
  { path: 'resumen', component: Resumen },
  { path: 'mapa', component: Mapa },
  { path: 'temas', component: Temas },
  { path: 'mis-convenios', component: MisConvenios },
  { path: 'aliados', component: ListaAliados },
  { path: 'entidades', component: ListaEntidades },
  { path: 'login', component: InicioSesion },
  { path: 'interno', component: AreaInterna, canActivate: [exigirSesion] },
  { path: 'interno/registrar', component: RegistrarInteraccion, canActivate: [exigirSesion] },
];
