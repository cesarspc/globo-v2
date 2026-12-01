import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Router, RouterLink } from '@angular/router';
import { Sesion } from './sesion';

@Component({
  selector: 'app-area-interna',
  imports: [MatButtonModule, RouterLink],
  templateUrl: './area-interna.html',
})
export class AreaInterna {
  protected readonly sesion = inject(Sesion);
  private readonly router = inject(Router);

  protected cerrarSesion(): void {
    this.sesion.cerrar();
    this.router.navigateByUrl('/login');
  }
}
