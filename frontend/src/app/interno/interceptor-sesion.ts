import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { Sesion } from './sesion';

/**
 * Las llamadas a /api/interno/ llevan el token de la sesión. Si el servidor responde 401 (sesión vencida o inválida),
 * se cierra la sesión y se lleva a iniciar sesión. Las llamadas públicas no se tocan.
 */
export const interceptorSesion: HttpInterceptorFn = (peticion, siguiente) => {
  const sesion = inject(Sesion);
  const router = inject(Router);
  const esInterna = peticion.url.startsWith('/api/interno/');
  const token = sesion.token();
  const conToken =
    esInterna && token ? peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : peticion;

  return siguiente(conToken).pipe(
    catchError((error) => {
      if (esInterna && error.status === 401) {
        sesion.cerrar();
        router.navigateByUrl('/login');
      }
      return throwError(() => error);
    }),
  );
};
