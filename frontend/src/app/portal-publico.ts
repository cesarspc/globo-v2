import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

@Component({
  selector: 'app-portal-publico',
  imports: [RouterLink],
  templateUrl: './portal-publico.html',
})
export class PortalPublico {
  private readonly router = inject(Router);
  protected readonly modulosDeDatos = [
    { nombre: 'Interacciones', ruta: '/interacciones' },
    { nombre: 'Resumen e indicadores', ruta: '/resumen' },
    { nombre: 'Mapa de países', ruta: '/mapa' },
    { nombre: 'Aliados', ruta: '/aliados' },
    { nombre: 'Entidades distritales', ruta: '/entidades' },
    { nombre: 'Temas de interés', ruta: '/temas' },
    { nombre: 'Arma tu reporte', ruta: '/reportes' },
  ];

  protected buscar(evento: Event, consulta: string): void {
    evento.preventDefault();
    void this.router.navigate(['/interacciones'], { queryParams: { texto: consulta.trim() || null } });
  }
}
