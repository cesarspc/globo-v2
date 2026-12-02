import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { Sesion } from './interno/sesion';
import { ChatGlobo } from './chat/chat-globo';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ChatGlobo],
  selector: 'app-root',
  templateUrl: './app.html',
  host: { '(document:click)': 'cerrarModulosFuera($event)' },
})
export class App {
  private readonly router = inject(Router);
  protected readonly sesion = inject(Sesion);
  private readonly url = toSignal(this.router.events.pipe(
    filter((evento) => evento instanceof NavigationEnd),
    map((evento) => evento.urlAfterRedirects.split(/[?#]/, 1)[0]),
  ), { initialValue: this.router.url });

  protected readonly menuAbierto = signal(false);
  protected readonly esInterno = computed(() => /^\/interno(?:\/|$)/.test(this.url()));
  protected readonly mostrarChat = computed(() => !this.esLogin() && (this.sesion.nombre() !== null
    || ['/interacciones', '/mis-convenios', '/reportes', '/reportes-publicados'].includes(this.url())));
  protected readonly esTablero = computed(() => this.url() === '/interno');
  protected readonly esLogin = computed(() => this.url() === '/login');
  protected readonly grupos = [
    { nombre: 'Datos y cooperación', paginas: [
      { nombre: 'Interacciones', ruta: '/interacciones' },
      { nombre: 'Resumen', ruta: '/resumen' },
      { nombre: 'Mapa', ruta: '/mapa' },
      { nombre: 'Aliados', ruta: '/aliados' },
      { nombre: 'Entidades', ruta: '/entidades' },
      { nombre: 'Temas de interés', ruta: '/temas' },
      { nombre: 'Reportes', ruta: '/reportes' },
      { nombre: 'Reportes publicados', ruta: '/reportes-publicados' },
    ] },
    { nombre: 'Oportunidades', paginas: [
      { nombre: 'Convocatorias', ruta: '/convocatorias' },
      { nombre: 'Necesidades del Distrito', ruta: '/necesidades' },
      { nombre: 'Mis convenios', ruta: '/mis-convenios' },
    ] },
  ];

  protected cerrarModulosFuera(evento: MouseEvent): void {
    if (this.menuAbierto() && evento.target instanceof Element
        && !evento.target.closest('.navegacion-modulos')) {
      this.menuAbierto.set(false);
    }
  }

  protected cerrarModulosAlSalir(evento: FocusEvent): void {
    const menu = evento.currentTarget;
    const destino = evento.relatedTarget;
    if (menu instanceof HTMLElement && !(destino instanceof Node && menu.contains(destino))) {
      this.menuAbierto.set(false);
    }
  }

  protected cerrarSesion(): void {
    this.sesion.cerrar();
    void this.router.navigateByUrl('/login');
  }
}
