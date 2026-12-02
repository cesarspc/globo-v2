import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { routes } from '../app.routes';
import { interceptorSesion } from './interceptor-sesion';
import { Sesion } from './sesion';

describe('Interceptor de sesión', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideHttpClient(withInterceptors([interceptorSesion])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  function iniciarSesion() {
    TestBed.inject(Sesion).iniciar('servidor.demo', 'globo2026').subscribe();
    http.expectOne('/api/sesion').flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
  }

  it('envía el token en las llamadas internas y no en las públicas', () => {
    iniciarSesion();
    const cliente = TestBed.inject(HttpClient);

    cliente.get('/api/interno/opciones-interaccion').subscribe();
    cliente.get('/api/interacciones').subscribe();

    expect(http.expectOne('/api/interno/opciones-interaccion').request.headers.get('Authorization')).toBe(
      'Bearer token-de-prueba',
    );
    expect(http.expectOne('/api/interacciones').request.headers.has('Authorization')).toBe(false);
  });

  it('si el servidor responde 401, cierra la sesión y lleva a iniciar sesión', async () => {
    iniciarSesion();
    TestBed.inject(HttpClient)
      .get('/api/interno/opciones-interaccion')
      .subscribe({ error: () => undefined });

    http
      .expectOne('/api/interno/opciones-interaccion')
      .flush('', { status: 401, statusText: 'Unauthorized' });
    await TestBed.inject(ApplicationRef).whenStable();

    expect(TestBed.inject(Sesion).nombre()).toBeNull();
    expect(TestBed.inject(Router).url).toBe('/login');
  });

  it('envía el token también en las consultas del chat cuando hay sesión, y no cuando no la hay', () => {
    const cliente = TestBed.inject(HttpClient);

    cliente.post('/api/chat/flujo', {}).subscribe();
    expect(http.expectOne('/api/chat/flujo').request.headers.has('Authorization')).toBe(false);

    iniciarSesion();
    cliente.post('/api/chat/flujo', {}).subscribe();
    expect(http.expectOne('/api/chat/flujo').request.headers.get('Authorization')).toBe('Bearer token-de-prueba');
  });
});
