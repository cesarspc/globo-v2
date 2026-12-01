import { Component, inject, signal } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { Sesion } from './sesion';

@Component({
  selector: 'app-inicio-sesion',
  imports: [MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './inicio-sesion.html',
})
export class InicioSesion {
  private readonly sesion = inject(Sesion);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly error = signal('');
  protected readonly entrando = signal(false);
  protected readonly verClave = signal(false);

  protected entrar(evento: Event, usuario: string, clave: string): void {
    evento.preventDefault();
    if (this.entrando()) return;
    if (!usuario.trim() || !clave) {
      this.error.set('Escribe tu usuario y contraseña.');
      return;
    }

    this.error.set('');
    this.entrando.set(true);
    this.sesion.iniciar(usuario.trim(), clave).pipe(finalize(() => this.entrando.set(false))).subscribe({
      next: () => {
        const destino = this.ruta.snapshot.queryParamMap.get('destino');
        const rutasInternas = ['/interno/registrar', '/interno/publicar-necesidad'];
        void this.router.navigateByUrl(destino && rutasInternas.includes(destino) ? destino : '/interno');
      },
      error: (e) => this.error.set(e.error?.mensaje ?? 'No se pudo iniciar sesión. Intenta de nuevo.'),
    });
  }
}
