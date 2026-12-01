import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { ListaAliados } from './aliados/lista-aliados';
import { AreaInterna } from './interno/area-interna';
import { InicioSesion } from './interno/inicio-sesion';
import { Sesion } from './interno/sesion';
import { PortalPublico } from './portal-publico';

const exigirSesion: CanActivateFn = () =>
  inject(Sesion).nombre() !== null || inject(Router).createUrlTree(['/login']);

export const routes: Routes = [
  { path: '', component: PortalPublico },
  { path: 'aliados', component: ListaAliados },
  { path: 'login', component: InicioSesion },
  { path: 'interno', component: AreaInterna, canActivate: [exigirSesion] },
];
