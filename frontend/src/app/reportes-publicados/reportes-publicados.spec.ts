import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { ReportesPublicados } from './reportes-publicados';

describe('Reportes publicados', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'reportes-publicados', component: ReportesPublicados }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  const publicados = [
    {
      titulo: 'Cooperación educativa por administración',
      categoria: 'Educación',
      descripcion: 'Cuánto se movilizó en cada administración.',
      fecha: '2026-11-20',
      enlace: '/reportes?agrupacion=sector&cruce=administracion&medida=valorTotal',
    },
    {
      titulo: 'Interacciones en salud',
      categoria: 'Salud',
      descripcion: null,
      fecha: '2026-03-05',
      enlace: '/reportes?agrupacion=estado&medida=interacciones',
    },
  ];

  function reportes(el: HTMLElement) {
    return Array.from(el.querySelectorAll('.lista-publicaciones li')).map((li) => ({
      titulo: li.querySelector('h3')!.textContent!.trim(),
      descripcion: li.querySelector('p.descripcion')?.textContent!.trim() ?? null,
      fecha: li.querySelector('time')!.textContent!.trim(),
    }));
  }

  it('al abrir muestra todos los reportes publicados con su título, descripción y fecha', async () => {
    const harness = await RouterTestingHarness.create('/reportes-publicados');
    // Sin elegir categoría: todos, en el orden del servidor (del más reciente al más antiguo).
    http.expectOne((r) => r.url === '/api/reportes-publicados' && r.params.keys().length === 0).flush(publicados);
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(reportes(harness.routeNativeElement!)).toEqual([
      {
        titulo: 'Cooperación educativa por administración',
        descripcion: 'Cuánto se movilizó en cada administración.',
        fecha: '20/11/2026',
      },
      { titulo: 'Interacciones en salud', descripcion: null, fecha: '05/03/2026' },
    ]);
  });

  it('cada reporte enlaza a Reportes con su configuración', async () => {
    const harness = await RouterTestingHarness.create('/reportes-publicados');
    http.expectOne((r) => r.url === '/api/reportes-publicados' && r.params.keys().length === 0).flush(publicados);
    await harness.fixture.whenStable();
    harness.detectChanges();

    const enlaces = Array.from(harness.routeNativeElement!.querySelectorAll<HTMLAnchorElement>('.lista-publicaciones li a'));
    expect(enlaces.map((a) => a.textContent!.trim())).toEqual(['Ver el reporte', 'Ver el reporte']);
    expect(enlaces.map((a) => a.getAttribute('href'))).toEqual([
      '/reportes?agrupacion=sector&cruce=administracion&medida=valorTotal',
      '/reportes?agrupacion=estado&medida=interacciones',
    ]);
  });

  it('ofrece las categorías del servidor y al elegir una muestra solo sus reportes', async () => {
    const harness = await RouterTestingHarness.create('/reportes-publicados');
    http.expectOne('/api/reportes-publicados/categorias').flush(['Educación', 'Salud']);
    http.expectOne((r) => r.url === '/api/reportes-publicados' && r.params.keys().length === 0).flush(publicados);
    await harness.fixture.whenStable();
    harness.detectChanges();
    const el = harness.routeNativeElement!;

    const lista = el.querySelector<HTMLSelectElement>('select[name="categoria"]')!;
    expect(Array.from(lista.options).map((o) => o.textContent!.trim())).toEqual(['Todas', 'Educación', 'Salud']);

    lista.value = 'Salud';
    lista.dispatchEvent(new Event('change'));
    await harness.fixture.whenStable();
    http.expectOne((r) => r.url === '/api/reportes-publicados' && r.params.get('categoria') === 'Salud')
      .flush([publicados[1]]);
    await harness.fixture.whenStable();
    harness.detectChanges();
    expect(reportes(el).map((r) => r.titulo)).toEqual(['Interacciones en salud']);

    // Volver a "Todas" pide la lista sin filtro.
    lista.value = '';
    lista.dispatchEvent(new Event('change'));
    await harness.fixture.whenStable();
    http.expectOne((r) => r.url === '/api/reportes-publicados' && r.params.keys().length === 0).flush(publicados);
    http.verify();
  });
});
