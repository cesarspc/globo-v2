import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { Sesion } from './interno/sesion';
import { PortalPublico } from './portal-publico';

const exigirSesion: CanActivateFn = (_ruta, estado) =>
  inject(Sesion).nombre() !== null || inject(Router).createUrlTree(['/login'], {
    queryParams: estado.url === '/interno' ? {} : { destino: estado.url },
  });

export const routes: Routes = [
  {
    path: 'interno/ruta-cooperacion',
    canActivate: [exigirSesion],
    loadComponent: () => import('./cooperacion/ruta-cooperacion').then(m => m.RutaCooperacion),
    title: 'Ruta de cooperación · GLOBO',
  },
  { path: '', component: PortalPublico, title: 'Bogotá en el mundo · GLOBO' },
  {
    path: 'interacciones',
    loadComponent: () => import('./interacciones/consulta-interacciones').then((m) => m.ConsultaInteracciones),
    title: 'Interacciones · GLOBO',
  },
  {
    path: 'resumen',
    loadComponent: () => import('./resumen/resumen').then((m) => m.Resumen),
    title: 'Resumen e indicadores · GLOBO',
  },
  {
    path: 'mapa',
    loadComponent: () => import('./mapa/mapa').then((m) => m.Mapa),
    title: 'Mapa de países · GLOBO',
  },
  {
    path: 'temas',
    loadComponent: () => import('./temas/temas').then((m) => m.Temas),
    title: 'Temas de interés · GLOBO',
  },
  {
    path: 'mis-convenios',
    loadComponent: () => import('./mis-convenios/mis-convenios').then((m) => m.MisConvenios),
    title: 'Mis convenios · GLOBO',
  },
  {
    path: 'aliados',
    loadComponent: () => import('./aliados/lista-aliados').then((m) => m.ListaAliados),
    title: 'Aliados · GLOBO',
  },
  {
    path: 'entidades',
    loadComponent: () => import('./entidades/lista-entidades').then((m) => m.ListaEntidades),
    title: 'Entidades distritales · GLOBO',
  },
  {
    path: 'reportes',
    loadComponent: () => import('./reportes/reportes').then((m) => m.Reportes),
    title: 'Arma tu reporte · GLOBO',
  },
  {
    path: 'reportes-publicados',
    loadComponent: () => import('./reportes-publicados/reportes-publicados').then((m) => m.ReportesPublicados),
    title: 'Reportes publicados · GLOBO',
  },
  {
    path: 'necesidades',
    loadComponent: () => import('./necesidades/necesidades').then((m) => m.Necesidades),
    title: 'Necesidades del Distrito · GLOBO',
  },
  {
    path: 'convocatorias',
    loadComponent: () => import('./convocatorias/convocatorias').then((m) => m.Convocatorias),
    title: 'Convocatorias · GLOBO',
  },
  {
    path: 'login',
    loadComponent: () => import('./interno/inicio-sesion').then((m) => m.InicioSesion),
    title: 'Acceso servidores públicos · GLOBO',
  },
  {
    path: 'interno',
    loadComponent: () => import('./interno/area-interna').then((m) => m.AreaInterna),
    canActivate: [exigirSesion],
    title: 'Panel de trabajo · GLOBO',
  },
  {
    path: 'interno/registrar',
    loadComponent: () => import('./interno/registrar-interaccion').then((m) => m.RegistrarInteraccion),
    canActivate: [exigirSesion],
    title: 'Registrar interacción · GLOBO',
  },
  {
    path: 'interno/resumen-diario',
    loadComponent: () => import('./resumen-diario/resumen-diario').then((m) => m.ResumenDiario),
    canActivate: [exigirSesion],
    title: 'Resumen diario · GLOBO',
  },
  {
    path: 'interno/publicar-necesidad',
    loadComponent: () => import('./necesidades/publicar-necesidad').then((m) => m.PublicarNecesidad),
    canActivate: [exigirSesion],
    title: 'Publicar necesidad · GLOBO',
  },
];
