import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DibujanteDeGraficas, Grafica } from '../graficas/dibujante-de-graficas';
import { Reportes } from './reportes';

/** El entorno de pruebas no dibuja gráficas: este dibujante falso solo anota qué se le pidió dibujar. */
class DibujanteFalso {
  llamadas: Grafica[] = [];
  dibujar(_lienzo: HTMLCanvasElement, grafica: Grafica): void {
    this.llamadas.push(grafica);
  }
  liberar(): void {}
}

describe('Reportes', () => {
  let http: HttpTestingController;
  let dibujante: DibujanteFalso;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Reportes],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DibujanteDeGraficas, useClass: DibujanteFalso },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    dibujante = TestBed.inject(DibujanteDeGraficas) as unknown as DibujanteFalso;
  });

  const opciones = {
    agrupaciones: [
      { clave: 'anio', etiqueta: 'Año de inicio' },
      { clave: 'estado', etiqueta: 'Estado' },
      { clave: 'entidad', etiqueta: 'Entidad' },
    ],
    medidas: [
      { clave: 'interacciones', etiqueta: 'Interacciones' },
      { clave: 'valorTotal', etiqueta: 'Valor total (COP)' },
    ],
    anios: [2024, 2025, 2026],
    estados: ['TERMINADO', 'VIGENTE'],
    entidades: ['Secretaría de Ambiente'],
    paises: ['FRANCIA', 'PERU'],
  };

  const porAnio = {
    agrupacion: 'Año de inicio',
    medida: 'Interacciones',
    filas: [
      { grupo: '2024', valor: 9 },
      { grupo: '2025', valor: 26 },
      { grupo: '2026', valor: 15 },
    ],
  };

  async function abrir() {
    const fixture = TestBed.createComponent(Reportes);
    await fixture.whenStable();
    http.expectOne('/api/reportes/opciones').flush(opciones);
    http.expectOne((r) => r.url === '/api/reportes' && r.params.toString() === 'agrupacion=anio&medida=interacciones')
      .flush(porAnio);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  function tabla(el: HTMLElement) {
    return {
      encabezados: Array.from(el.querySelectorAll('.tabla-datos th')).map((th) => th.textContent!.trim()),
      filas: Array.from(el.querySelectorAll('.tabla-datos tbody tr')).map((tr) =>
        Array.from(tr.querySelectorAll('td')).map((td) => td.textContent!.trim()),
      ),
    };
  }

  function elegir(el: HTMLElement, nombre: string, valor: string) {
    const lista = el.querySelector<HTMLSelectElement>(`select[name="${nombre}"]`)!;
    lista.value = valor;
    lista.dispatchEvent(new Event('change'));
  }

  function enlace(el: HTMLElement, texto: string) {
    return Array.from(el.querySelectorAll<HTMLAnchorElement>('a')).find((a) => a.textContent!.includes(texto))!;
  }

  it('sin elegir nada muestra las interacciones por año en una tabla y una gráfica', async () => {
    const { el } = await abrir();

    expect(tabla(el)).toEqual({
      encabezados: ['Año de inicio', 'Interacciones'],
      filas: [['2024', '9'], ['2025', '26'], ['2026', '15']],
    });
    const grafica = dibujante.llamadas.at(-1)!;
    expect(grafica.titulo).toBe('Interacciones por año de inicio');
    expect(grafica.tipo).toBe('barras');
    expect(grafica.etiquetas).toEqual(['2024', '2025', '2026']);
    expect(grafica.valores).toEqual([9, 26, 15]);
    expect(el.querySelector('.titulo-grafica')!.textContent!.trim()).toBe('Interacciones por año de inicio');
  });

  it('ofrece las agrupaciones, las medidas y los filtros que da el servidor', async () => {
    const { el } = await abrir();

    const textos = (nombre: string) =>
      Array.from(el.querySelectorAll(`select[name="${nombre}"] option`)).map((o) => o.textContent!.trim());
    expect(textos('agrupacion')).toEqual(['Año de inicio', 'Estado', 'Entidad']);
    expect(textos('medida')).toEqual(['Interacciones', 'Valor total (COP)']);
    expect(textos('anio')).toEqual(['Todos', '2024', '2025', '2026']);
    expect(textos('estado')).toEqual(['Todos', 'TERMINADO', 'VIGENTE']);
    expect(textos('entidad')).toEqual(['Todas', 'Secretaría de Ambiente']);
    expect(textos('pais')).toEqual(['Todos', 'FRANCIA', 'PERU']);
  });

  it('al cambiar agrupación, medida y filtros pide el reporte elegido y lo muestra', async () => {
    const { fixture, el } = await abrir();

    elegir(el, 'agrupacion', 'entidad');
    await fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=entidad&medida=interacciones').flush({
      agrupacion: 'Entidad', medida: 'Interacciones', filas: [{ grupo: 'Secretaría de Ambiente', valor: 3 }],
    });
    elegir(el, 'medida', 'valorTotal');
    await fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=entidad&medida=valorTotal').flush({
      agrupacion: 'Entidad', medida: 'Valor total (COP)', filas: [{ grupo: 'Secretaría de Ambiente', valor: 1250001 }],
    });
    elegir(el, 'anio', '2025');
    await fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=entidad&medida=valorTotal&anio=2025').flush({
      agrupacion: 'Entidad', medida: 'Valor total (COP)', filas: [{ grupo: 'Secretaría de Ambiente', valor: 1000000 }],
    });
    await fixture.whenStable();

    expect(tabla(el)).toEqual({
      encabezados: ['Entidad', 'Valor total (COP)'],
      filas: [['Secretaría de Ambiente', '1.000.000']],
    });
    const grafica = dibujante.llamadas.at(-1)!;
    expect(grafica.tipo).toBe('barras-horizontales');
    expect(grafica.serie).toBe('Valor total (COP)');
    expect(grafica.valores).toEqual([1000000]);

    // Quitar un filtro vuelve a pedir el reporte sin él.
    elegir(el, 'anio', '');
    await fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=entidad&medida=valorTotal').flush({
      agrupacion: 'Entidad', medida: 'Valor total (COP)', filas: [],
    });
    await fixture.whenStable();
    expect(el.querySelector('.sin-resultados')!.textContent).toContain('No hay interacciones con estos filtros');
    http.verify();
  });

  it('los enlaces de descarga llevan el reporte elegido en CSV y en JSON', async () => {
    const { fixture, el } = await abrir();

    expect(enlace(el, 'Descargar CSV').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=anio&medida=interacciones&formato=csv');
    expect(enlace(el, 'Descargar CSV').hasAttribute('download')).toBe(true);

    elegir(el, 'agrupacion', 'estado');
    elegir(el, 'pais', 'PERU');
    await fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=estado&medida=interacciones&pais=PERU').flush({
      agrupacion: 'Estado', medida: 'Interacciones', filas: [{ grupo: 'VIGENTE', valor: 2 }],
    });
    await fixture.whenStable();

    expect(enlace(el, 'Descargar CSV').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=estado&medida=interacciones&pais=PERU&formato=csv');
    expect(enlace(el, 'Descargar JSON').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=estado&medida=interacciones&pais=PERU&formato=json');
  });

  it('si el servidor falla avisa que no se pudo armar el reporte', async () => {
    const fixture = TestBed.createComponent(Reportes);
    await fixture.whenStable();
    http.expectOne('/api/reportes/opciones').flush(opciones);
    http.expectOne((r) => r.url === '/api/reportes').flush('', { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!.textContent)
      .toContain('No se pudo armar el reporte');
  });
});
