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
  // Con sesión, el chat también lleva el token: así el servidor sabe de quién es el historial.
  const esChat = peticion.url.startsWith('/api/chat');
  const token = sesion.token();
  const conToken =
    (esInterna || esChat) && token ? peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : peticion;

  return siguiente(conToken).pipe(
    catchError((error) => {
      if ((esInterna || (esChat && token)) && error.status === 401) {
        sesion.cerrar();
        router.navigateByUrl('/login');
      }
      return throwError(() => error);
    }),
  );
};
