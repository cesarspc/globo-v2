import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

describe('App', () => {
  beforeEach(() => sessionStorage.clear());

  it('identifica GLOBO y ofrece el acceso institucional en el portal', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const pagina: HTMLElement = fixture.nativeElement;
    expect(pagina.querySelector('app-chat-globo')).not.toBeNull();
    expect(pagina.querySelector('.marca')?.textContent).toContain('GLOBO');
    const acceso = pagina.querySelector('a[href="/login"]');
    expect(acceso?.textContent).toContain('Acceso servidores públicos');
  });

  it('el menú Explorar lleva de "Interacciones" a "Aliados" y de vuelta', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    expect(el.querySelector('.navegacion-modulos button')?.getAttribute('aria-expanded')).toBe('true');

    enlace('Aliados').click();
    await fixture.whenStable();
    expect(router.url).toBe('/aliados');
    expect(el.querySelector('app-lista-aliados')).not.toBeNull();

    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/interacciones');
    expect(el.querySelector('app-lista-interacciones')).not.toBeNull();
  });

  it('cierra Explorar cuando el foco pasa al siguiente control de la cabecera', async () => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient()],
    });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const pagina: HTMLElement = fixture.nativeElement;
    const boton = pagina.querySelector<HTMLButtonElement>('.navegacion-modulos button')!;
    boton.click();
    await fixture.whenStable();
    expect(boton.getAttribute('aria-expanded')).toBe('true');

    const modulo = pagina.querySelector('#modulos-publicos a')!;
    const siguiente = pagina.querySelector('.navegacion-portal > a[href="/convocatorias"]')!;
    modulo.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: siguiente }));
    await fixture.whenStable();
    expect(boton.getAttribute('aria-expanded')).toBe('false');
  });

  it('el menú Explorar lleva a "Entidades" y de vuelta a "Interacciones"', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Entidades').click();
    await fixture.whenStable();
    expect(router.url).toBe('/entidades');
    expect(el.querySelector('app-lista-entidades')).not.toBeNull();

    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/interacciones');
    expect(el.querySelector('app-lista-interacciones')).not.toBeNull();
  });

  it('el menú tiene la entrada "Resumen", que lleva al resumen', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Resumen').click();
    await fixture.whenStable();
    expect(router.url).toBe('/resumen');
    expect(el.querySelector('app-resumen')).not.toBeNull();

    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/interacciones');
    expect(el.querySelector('app-lista-interacciones')).not.toBeNull();
  });

  it('el menú tiene la entrada "Mapa", que lleva al mapa', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Mapa').click();
    await fixture.whenStable();
    expect(router.url).toBe('/mapa');
    expect(el.querySelector('app-mapa')).not.toBeNull();

    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/interacciones');
    expect(el.querySelector('app-lista-interacciones')).not.toBeNull();
  });

  it('el menú tiene la entrada "Temas de interés", que lleva a los temas', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.includes('Temas de interés'),
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/temas');
    expect(el.querySelector('app-temas')).not.toBeNull();
  });

  it('el menú tiene la entrada "Reportes", que lleva a armar un reporte sin pedir sesión', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.trim() === 'Reportes',
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/reportes');
    expect(el.querySelector('app-reportes')).not.toBeNull();
  });

  it('el menú tiene la entrada "Reportes publicados", que lleva a la página sin pedir sesión', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.trim() === 'Reportes publicados',
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/reportes-publicados');
    expect(el.querySelector('app-reportes-publicados')).not.toBeNull();
  });

  it('el menú tiene la entrada "Mis convenios", que lleva a la búsqueda por nombre', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLButtonElement>('.navegacion-modulos button')!.click();
    await fixture.whenStable();
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.includes('Mis convenios'),
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/mis-convenios');
    expect(el.querySelector('app-mis-convenios')).not.toBeNull();
  });
});
