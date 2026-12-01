import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { ListaAliados } from './aliados/lista-aliados';
import { ListaEntidades } from './entidades/lista-entidades';
import { AreaInterna } from './interno/area-interna';
import { InicioSesion } from './interno/inicio-sesion';
import { RegistrarInteraccion } from './interno/registrar-interaccion';
import { Sesion } from './interno/sesion';
import { PortalPublico } from './portal-publico';

const exigirSesion: CanActivateFn = () =>
  inject(Sesion).nombre() !== null || inject(Router).createUrlTree(['/login']);

export const routes: Routes = [
  { path: '', component: PortalPublico },
  { path: 'aliados', component: ListaAliados },
  { path: 'entidades', component: ListaEntidades },
  { path: 'login', component: InicioSesion },
  { path: 'interno', component: AreaInterna, canActivate: [exigirSesion] },
  { path: 'interno/registrar', component: RegistrarInteraccion, canActivate: [exigirSesion] },
];
