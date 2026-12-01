import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { tap } from 'rxjs';

interface RespuestaSesion {
  token: string;
  nombre: string;
}

// La sesión vive en el almacenamiento de la pestaña: sobrevive a una recarga y se borra al cerrar la pestaña.
const CLAVE_TOKEN = 'globo.token';
const CLAVE_NOMBRE = 'globo.nombre';

@Injectable({ providedIn: 'root' })
export class Sesion {
  private readonly http = inject(HttpClient);
  readonly nombre = signal<string | null>(sessionStorage.getItem(CLAVE_NOMBRE));

  iniciar(usuario: string, clave: string) {
    return this.http.post<RespuestaSesion>('/api/sesion', { usuario, clave }).pipe(
      tap((respuesta) => {
        sessionStorage.setItem(CLAVE_TOKEN, respuesta.token);
        sessionStorage.setItem(CLAVE_NOMBRE, respuesta.nombre);
        this.nombre.set(respuesta.nombre);
      }),
    );
  }

  token(): string | null {
    return sessionStorage.getItem(CLAVE_TOKEN);
  }

  cerrar(): void {
    sessionStorage.removeItem(CLAVE_TOKEN);
    sessionStorage.removeItem(CLAVE_NOMBRE);
    this.nombre.set(null);
  }
}
