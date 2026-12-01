import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';

describe('Necesidades y convocatorias', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide iniciar sesión para abrir el formulario de publicación', async () => {
    await RouterTestingHarness.create('/interno/publicar-necesidad');
    const router = TestBed.inject(Router);
    expect(router.parseUrl(router.url).queryParams['destino']).toBe('/interno/publicar-necesidad');
  });

  it('publica una necesidad y ofrece consultar el resultado en el portal', async () => {
    sessionStorage.setItem('globo.nombre', 'Servidor Demo');
    const harness = await RouterTestingHarness.create('/interno/publicar-necesidad');
    const formulario = harness.routeNativeElement!;
    const datos = {
      titulo: 'Movilidad segura',
      descripcion: 'Buscamos asistencia técnica.',
      contacto: 'cooperacion@example.org',
    };
    for (const [campo, valor] of Object.entries(datos)) {
      const entrada = formulario.querySelector<HTMLInputElement | HTMLTextAreaElement>(`[name=${campo}]`)!;
      entrada.value = valor;
      entrada.dispatchEvent(new Event('input'));
    }
    formulario.querySelector('form')!.dispatchEvent(new Event('submit'));
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/necesidades' });
    expect(peticion.request.body).toEqual(datos);
    peticion.flush(null, { status: 201, statusText: 'Created' });
    harness.detectChanges();
    expect(formulario.textContent).toContain('La necesidad se publicó');

    sessionStorage.clear();
    await harness.navigateByUrl('/necesidades');
    const consulta = http.expectOne({ method: 'GET', url: '/api/necesidades' });
    expect(consulta.request.headers.has('Authorization')).toBe(false);
    consulta.flush([{ id: 1, ...datos }]);
    harness.detectChanges();
    for (const valor of Object.values(datos)) {
      expect(harness.routeNativeElement!.textContent).toContain(valor);
    }
  });

  function consultaDeConvocatorias() {
    return http.expectOne(
      (r) => r.method === 'GET' && r.url === '/api/interacciones'
        && r.params.get('estado') === 'VIGENTE' && r.params.get('esAplicacion') === 'true',
    );
  }

  it('muestra los datos y el enlace de postulación de una convocatoria vigente', async () => {
    const harness = await RouterTestingHarness.create('/convocatorias');
    consultaDeConvocatorias().flush([{
      codigo: '2026-0010',
      nombre: 'Curso de movilidad sostenible',
      descripcion: 'Curso para equipos de movilidad.',
      aliados: [{ nombre: 'Universidad aliada', nacionalidad: 'CANADA' }],
      fechaInicio: '2026-12-01',
      fechaFinalizacion: null,
      enlacePostulacion: 'https://example.org/curso',
    }]);
    harness.detectChanges();
    const pantalla = harness.routeNativeElement!;
    expect(pantalla.textContent).toContain('Curso de movilidad sostenible');
    expect(pantalla.textContent).toContain('Curso para equipos de movilidad.');
    expect(pantalla.textContent).toContain('Universidad aliada');
    expect(pantalla.querySelector('time')?.dateTime).toBe('2026-12-01');
    expect(pantalla.querySelector('a')?.href).toBe('https://example.org/curso');
  });

  it('informa cuando no hay convocatorias vigentes', async () => {
    const harness = await RouterTestingHarness.create('/convocatorias');
    consultaDeConvocatorias().flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement!.textContent).toContain('No hay convocatorias vigentes');
  });
});
