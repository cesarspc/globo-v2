import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { Sesion } from './sesion';

@Component({
  selector: 'app-inicio-sesion',
  imports: [MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './inicio-sesion.html',
})
export class InicioSesion {
  private readonly sesion = inject(Sesion);
  private readonly router = inject(Router);

  protected readonly error = signal('');

  protected entrar(evento: Event, usuario: string, clave: string): void {
    evento.preventDefault();
    this.sesion.iniciar(usuario, clave).subscribe({
      next: () => this.router.navigateByUrl('/interno'),
      error: (e) => this.error.set(e.error?.mensaje ?? 'No se pudo iniciar sesión'),
    });
  }
}
