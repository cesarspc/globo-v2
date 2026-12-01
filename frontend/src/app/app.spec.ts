import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

describe('App', () => {
  it('muestra el banner de GLOBO', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('h1')?.textContent).toContain('GLOBO');
  });

  it('el menú debajo del banner lleva de "Interacciones" a "Aliados" y de vuelta', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    expect(el.querySelector('header.banner + nav')).not.toBeNull(); // el menú va justo debajo del banner

    enlace('Aliados').click();
    await fixture.whenStable();
    expect(router.url).toBe('/aliados');
    expect(el.querySelector('app-lista-aliados')).not.toBeNull();

    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/');
    expect(el.querySelector('app-lista-interacciones')).not.toBeNull();
  });

  it('el menú debajo del banner lleva a "Entidades" y de vuelta a "Interacciones"', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Entidades').click();
    await fixture.whenStable();
    expect(router.url).toBe('/entidades');
    expect(el.querySelector('app-lista-entidades')).not.toBeNull();

    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/');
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
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Resumen').click();
    await fixture.whenStable();
    expect(router.url).toBe('/resumen');
    expect(el.querySelector('app-resumen')).not.toBeNull();

    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/');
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
    const enlace = (texto: string) =>
      Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) => a.textContent!.includes(texto))!;

    enlace('Mapa').click();
    await fixture.whenStable();
    expect(router.url).toBe('/mapa');
    expect(el.querySelector('app-mapa')).not.toBeNull();

    enlace('Interacciones').click();
    await fixture.whenStable();
    expect(router.url).toBe('/');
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
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.includes('Temas de interés'),
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/temas');
    expect(el.querySelector('app-temas')).not.toBeNull();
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
    const enlace = Array.from(el.querySelectorAll<HTMLAnchorElement>('nav a')).find((a) =>
      a.textContent!.includes('Mis convenios'),
    )!;

    enlace.click();
    await fixture.whenStable();

    expect(router.url).toBe('/mis-convenios');
    expect(el.querySelector('app-mis-convenios')).not.toBeNull();
  });
});
