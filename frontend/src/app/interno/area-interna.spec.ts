import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';

describe('Área interna', () => {
  let http: HttpTestingController;
  let router: Router;

  function configurar() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  }

  beforeEach(() => {
    sessionStorage.clear();
    configurar();
  });

  function enviarFormulario(harness: RouterTestingHarness, usuario: string, clave: string) {
    const pantalla: HTMLElement = harness.routeNativeElement!;
    pantalla.querySelector<HTMLInputElement>('input[name=usuario]')!.value = usuario;
    pantalla.querySelector<HTMLInputElement>('input[name=clave]')!.value = clave;
    pantalla.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('al iniciar sesión muestra las acciones antes de los indicadores y la actividad reciente', async () => {
    const harness = await RouterTestingHarness.create('/login');

    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    const peticion = http.expectOne({ method: 'POST', url: '/api/sesion' });
    expect(peticion.request.body).toEqual({ usuario: 'servidor.demo', clave: 'globo2026' });
    peticion.flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();

    expect(router.url).toBe('/interno');
    http.expectOne('/api/interno/resumen-diario').flush({ edicion: null });
    http.expectOne('/api/indicadores').flush({
      totalInteracciones: 50, interaccionesVigentes: 12, aliados: 32, entidades: 20,
    });
    http.expectOne('/api/interacciones').flush([
      { codigo: '2026-0001', fechaRegistro: '2026-01-01', nombre: 'Convenio antiguo', estado: 'TERMINADO', entidades: [] },
      { codigo: '2026-0002', fechaRegistro: '2026-08-01', nombre: 'Convenio reciente', estado: 'VIGENTE', entidades: [] },
    ]);
    harness.detectChanges();

    const tablero = harness.routeNativeElement!;
    expect(tablero.textContent).toContain('Servidor Demo');
    expect([...tablero.querySelectorAll('h2')].map((h) => h.textContent)).toEqual([
      'Cooperación internacional hoy', 'Acciones de trabajo', 'Cooperación en cifras', 'Últimas interacciones registradas',
    ]);
    expect(tablero.querySelector('.cifras-tablero dd')?.textContent).toBe('50');
    expect(tablero.querySelector('.actividad-tablero strong')?.textContent).toBe('Convenio reciente');
  });

  it('muestra un mensaje de error en español cuando las credenciales son incorrectas y no entra', async () => {
    const harness = await RouterTestingHarness.create('/login');

    enviarFormulario(harness, 'servidor.demo', 'otra-clave');
    http
      .expectOne({ method: 'POST', url: '/api/sesion' })
      .flush({ mensaje: 'Usuario o contraseña incorrectos' }, { status: 401, statusText: 'Unauthorized' });
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(router.url).toBe('/login');
    expect(harness.routeNativeElement!.querySelector('.error')!.textContent).toContain(
      'Usuario o contraseña incorrectos',
    );
  });

  it('sin sesión, abrir el área interna lleva a iniciar sesión', async () => {
    await RouterTestingHarness.create('/interno');

    expect(router.url).toBe('/login');
  });

  it('al cerrar sesión, vuelve a iniciar sesión y ya no puede abrir el área interna', async () => {
    const harness = await RouterTestingHarness.create('/login');
    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    http.expectOne({ method: 'POST', url: '/api/sesion' }).flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();
    expect(router.url).toBe('/interno');

    const botones = Array.from(harness.routeNativeElement!.querySelectorAll('button'));
    botones.find((b) => b.textContent!.includes('Cerrar sesión'))!.click();
    await harness.fixture.whenStable();
    expect(router.url).toBe('/login');

    await harness.navigateByUrl('/interno');
    expect(router.url).toBe('/login');
  });

  it('al recargar la página con sesión iniciada, sigue en el área interna', async () => {
    const harness = await RouterTestingHarness.create('/login');
    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    http.expectOne({ method: 'POST', url: '/api/sesion' }).flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();
    expect(router.url).toBe('/interno');

    // Recargar: módulo nuevo (sin estado en memoria) pero con el mismo almacenamiento de la pestaña.
    TestBed.resetTestingModule();
    configurar();
    const recargada = await RouterTestingHarness.create('/interno');
    expect(router.url).toBe('/interno');
    expect(recargada.routeNativeElement!.textContent).toContain('Servidor Demo');

    // Cerrar sesión borra la sesión guardada: otra recarga lleva a iniciar sesión.
    const botones = Array.from(recargada.routeNativeElement!.querySelectorAll('button'));
    botones.find((b) => b.textContent!.includes('Cerrar sesión'))!.click();
    await recargada.fixture.whenStable();
    TestBed.resetTestingModule();
    configurar();
    await RouterTestingHarness.create('/interno');
    expect(router.url).toBe('/login');
  });

  it('el área interna ofrece "Registrar interacción", que lleva al formulario', async () => {
    const harness = await RouterTestingHarness.create('/login');
    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    http.expectOne({ method: 'POST', url: '/api/sesion' }).flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();

    const enlaces = Array.from(harness.routeNativeElement!.querySelectorAll('a'));
    enlaces.find((a) => a.textContent!.includes('Registrar interacción'))!.click();
    await harness.fixture.whenStable();

    expect(router.url).toBe('/interno/registrar');
    http
      .expectOne('/api/interno/opciones-interaccion')
      .flush({
        tiposAccion: [],
        tiposColaboracion: [],
        estados: [],
        tiposInstrumento: [],
        formalizaciones: [],
        reembolsables: [],
        monedas: [],
        monedaLocal: '',
        objetivos: [],
        politicas: [],
        programas: [],
        ods: [],
        planPorDefecto: { objetivoPdd: '', estrategiaPd: '', politicaPublica: '', programa: '', ods: '' },
        porDefecto: { tipoInstrumento: '', formalizacionLegal: '', reembolsable: '' },
        aliados: [],
        entidades: [],
      });
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement!.querySelector('form')).not.toBeNull();
  });

  it('sin sesión, abrir el formulario lleva a iniciar sesión', async () => {
    await RouterTestingHarness.create('/interno/registrar');

    expect(router.parseUrl(router.url).queryParams['destino']).toBe('/interno/registrar');
  });

  it('después de iniciar sesión retoma la publicación solicitada', async () => {
    const harness = await RouterTestingHarness.create('/interno/publicar-necesidad');
    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    http.expectOne('/api/sesion').flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();
    expect(router.url).toBe('/interno/publicar-necesidad');
  });

  it('sin sesión, abrir el resumen diario lleva a iniciar sesión', async () => {
    await RouterTestingHarness.create('/interno/resumen-diario');

    expect(router.parseUrl(router.url).queryParams['destino']).toBe('/interno/resumen-diario');
  });

  it('muestra automáticamente el resumen y permite abrir la ruta institucional', async () => {
    const harness = await RouterTestingHarness.create('/login');
    enviarFormulario(harness, 'servidor.demo', 'globo2026');
    http.expectOne({ method: 'POST', url: '/api/sesion' }).flush({ token: 'token-de-prueba', nombre: 'Servidor Demo' });
    await harness.fixture.whenStable();

    const enlaces = Array.from(harness.routeNativeElement!.querySelectorAll('a'));
    http.expectOne('/api/interno/resumen-diario').flush({ edicion: null });
    harness.detectChanges();
    expect(harness.routeNativeElement!.textContent).toContain('Todavía no hay una edición del resumen');
    enlaces.find((a) => a.textContent!.includes('Encontrar aliados por objetivo'))!.click();
    await harness.fixture.whenStable();

    expect(router.url).toBe('/interno/ruta-cooperacion');
    http.expectOne('/api/interno/ruta-cooperacion?ods=3').flush({ objetivos: [], aliados: [], objetivo: 'Salud' });
  });
});
