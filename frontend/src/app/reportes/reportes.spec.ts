import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { DibujanteDeGraficas, Grafica } from '../graficas/dibujante-de-graficas';
import { Sesion } from '../interno/sesion';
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

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'reportes', component: Reportes }]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DibujanteDeGraficas, useClass: DibujanteFalso },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    dibujante = TestBed.inject(DibujanteDeGraficas) as unknown as DibujanteFalso;
  });

  const opciones = {
    agrupaciones: [
      { clave: 'anio', etiqueta: 'Año de inicio' },
      { clave: 'administracion', etiqueta: 'Administración' },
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
    graficas: [
      { clave: 'auto', etiqueta: 'Automática' },
      { clave: 'barras', etiqueta: 'Barras verticales' },
      { clave: 'barras-horizontales', etiqueta: 'Barras horizontales' },
      { clave: 'lineas', etiqueta: 'Líneas' },
      { clave: 'rosca', etiqueta: 'Rosca' },
    ],
  };

  const porAnio = {
    agrupacion: 'Año de inicio',
    cruce: null,
    medida: 'Interacciones',
    columnas: ['Interacciones'],
    grafica: 'barras',
    graficasDisponibles: ['auto', 'barras', 'barras-horizontales', 'lineas', 'rosca'],
    filas: [
      { grupo: '2024', valores: [9] },
      { grupo: '2025', valores: [26] },
      { grupo: '2026', valores: [15] },
    ],
  };

  const estadoPorAdministracion = {
    agrupacion: 'Estado',
    cruce: 'Administración',
    medida: 'Interacciones',
    columnas: ['2020-2023', '2024-2027'],
    grafica: 'barras-horizontales',
    graficasDisponibles: ['auto', 'barras', 'barras-horizontales'],
    filas: [
      { grupo: 'TERMINADO', valores: [3, 24] },
      { grupo: 'VIGENTE', valores: [0, 16] },
    ],
  };

  /** Abre la página en la dirección dada y responde las opciones y el primer reporte. */
  async function abrir(direccion = '/reportes', parametros = 'agrupacion=anio&medida=interacciones', reporte: object = porAnio) {
    const harness = await RouterTestingHarness.create(direccion);
    http.expectOne('/api/reportes/opciones').flush(opciones);
    http.expectOne((r) => r.url === '/api/reportes' && r.params.toString() === parametros).flush(reporte);
    await harness.fixture.whenStable();
    harness.detectChanges();
    return { harness, el: harness.routeNativeElement! };
  }

  function tabla(el: HTMLElement) {
    return {
      encabezados: Array.from(el.querySelectorAll('.tabla-datos thead th')).map((th) => th.textContent!.trim()),
      filas: Array.from(el.querySelectorAll('.tabla-datos tbody tr')).map((tr) =>
        Array.from(tr.querySelectorAll('th, td')).map((c) => c.textContent!.trim()),
      ),
    };
  }

  function elegir(el: HTMLElement, nombre: string, valor: string) {
    const lista = el.querySelector<HTMLSelectElement>(`select[name="${nombre}"]`)!;
    lista.value = valor;
    lista.dispatchEvent(new Event('change'));
  }

  function elegido(el: HTMLElement, nombre: string) {
    return el.querySelector<HTMLSelectElement>(`select[name="${nombre}"]`)!.value;
  }

  function textos(el: HTMLElement, nombre: string) {
    return Array.from(el.querySelectorAll(`select[name="${nombre}"] option`)).map((o) => o.textContent!.trim());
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
    expect(grafica.series).toBeUndefined();
  });

  it('ofrece las agrupaciones, el cruce, las medidas y los filtros que da el servidor', async () => {
    const { el } = await abrir();

    expect(textos(el, 'agrupacion')).toEqual(['Año de inicio', 'Administración', 'Estado', 'Entidad']);
    // Para cruzar se ofrece todo menos lo que ya se eligió para agrupar.
    expect(textos(el, 'cruce')).toEqual(['Nada', 'Administración', 'Estado', 'Entidad']);
    expect(textos(el, 'medida')).toEqual(['Interacciones', 'Valor total (COP)']);
    expect(textos(el, 'anio')).toEqual(['Todos', '2024', '2025', '2026']);
    expect(textos(el, 'estado')).toEqual(['Todos', 'TERMINADO', 'VIGENTE']);
    expect(textos(el, 'entidad')).toEqual(['Todas', 'Secretaría de Ambiente']);
    expect(textos(el, 'pais')).toEqual(['Todos', 'FRANCIA', 'PERU']);
  });

  it('al cruzar con la administración muestra una columna por periodo y barras agrupadas con leyenda', async () => {
    const { harness, el } = await abrir();

    elegir(el, 'agrupacion', 'estado');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=estado&medida=interacciones').flush({
      ...porAnio, agrupacion: 'Estado', filas: [{ grupo: 'TERMINADO', valores: [27] }],
    });
    elegir(el, 'cruce', 'administracion');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=estado&cruce=administracion&medida=interacciones')
      .flush(estadoPorAdministracion);
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(tabla(el)).toEqual({
      encabezados: ['Estado', '2020-2023', '2024-2027'],
      filas: [['TERMINADO', '3', '24'], ['VIGENTE', '0', '16']],
    });
    const grafica = dibujante.llamadas.at(-1)!;
    expect(grafica.titulo).toBe('Interacciones por estado y administración');
    expect(grafica.tipo).toBe('barras-horizontales');
    expect(grafica.etiquetas).toEqual(['TERMINADO', 'VIGENTE']);
    expect(grafica.series!.map((s) => ({ nombre: s.nombre, valores: s.valores }))).toEqual([
      { nombre: '2020-2023', valores: [3, 0] },
      { nombre: '2024-2027', valores: [24, 16] },
    ]);
    expect(new Set(grafica.series!.map((s) => s.color)).size).toBe(2);
  });

  it('al agrupar por lo mismo que se estaba cruzando, quita el cruce', async () => {
    const { harness, el } = await abrir(
      '/reportes?agrupacion=estado&cruce=administracion',
      'agrupacion=estado&cruce=administracion&medida=interacciones',
      estadoPorAdministracion,
    );

    elegir(el, 'agrupacion', 'administracion');
    await harness.fixture.whenStable();

    http.expectOne((r) => r.params.toString() === 'agrupacion=administracion&medida=interacciones').flush(porAnio);
    http.verify();
  });

  it('se abre armado desde un enlace con agrupación, cruce, medida y filtros', async () => {
    const { el } = await abrir(
      '/reportes?agrupacion=estado&cruce=administracion&medida=valorTotal&anio=2025&pais=PERU',
      'agrupacion=estado&cruce=administracion&medida=valorTotal&anio=2025&pais=PERU',
      { ...estadoPorAdministracion, medida: 'Valor total (COP)', filas: [{ grupo: 'VIGENTE', valores: [0, 1000000] }] },
    );

    expect(elegido(el, 'agrupacion')).toBe('estado');
    expect(elegido(el, 'cruce')).toBe('administracion');
    expect(elegido(el, 'medida')).toBe('valorTotal');
    expect(elegido(el, 'anio')).toBe('2025');
    expect(elegido(el, 'pais')).toBe('PERU');
    expect(tabla(el).filas).toEqual([['VIGENTE', '0', '1.000.000']]);
  });

  it('la dirección de la página guarda lo elegido, para compartir el reporte', async () => {
    const { harness, el } = await abrir();

    elegir(el, 'agrupacion', 'estado');
    elegir(el, 'cruce', 'administracion');
    elegir(el, 'pais', 'PERU');
    await harness.fixture.whenStable();
    http.expectOne(() => true).flush(estadoPorAdministracion);
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/reportes?agrupacion=estado&cruce=administracion&medida=interacciones&pais=PERU');
  });

  it('dibuja el tipo elegido y lo conserva al compartir o seguir un enlace desde el chat', async () => {
    const { harness, el } = await abrir();

    elegir(el, 'grafica', 'lineas');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.url === '/api/reportes' && r.params.get('grafica') === 'lineas')
      .flush({ ...porAnio, grafica: 'lineas' });
    harness.detectChanges();
    const router = TestBed.inject(Router);
    expect(router.url).toContain('grafica=lineas');
    expect(dibujante.llamadas.at(-1)?.tipo).toBe('lineas');

    await router.navigateByUrl('/reportes?agrupacion=estado&grafica=rosca');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.url === '/api/reportes' && r.params.get('grafica') === 'rosca')
      .flush({ ...porAnio, agrupacion: 'Estado', grafica: 'rosca' });
    harness.detectChanges();
    expect(elegido(el, 'grafica')).toBe('rosca');
    expect(dibujante.llamadas.at(-1)?.tipo).toBe('rosca');
  });

  it('los enlaces de descarga llevan el reporte elegido en CSV y en JSON, con su cruce', async () => {
    const { harness, el } = await abrir();

    expect(enlace(el, 'Descargar CSV').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=anio&medida=interacciones&formato=csv');
    expect(enlace(el, 'Descargar CSV').hasAttribute('download')).toBe(true);

    elegir(el, 'agrupacion', 'estado');
    elegir(el, 'cruce', 'administracion');
    await harness.fixture.whenStable();
    http.expectOne(() => true).flush(estadoPorAdministracion);
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(enlace(el, 'Descargar CSV').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=estado&cruce=administracion&medida=interacciones&formato=csv');
    expect(enlace(el, 'Descargar JSON').getAttribute('href'))
      .toBe('/api/reportes?agrupacion=estado&cruce=administracion&medida=interacciones&formato=json');
  });

  it('si se cambia de opción antes de que llegue el reporte, muestra el último elegido y no uno viejo', async () => {
    const { harness, el } = await abrir();

    elegir(el, 'agrupacion', 'estado');
    await harness.fixture.whenStable();
    const vieja = http.expectOne((r) => r.params.toString() === 'agrupacion=estado&medida=interacciones');
    elegir(el, 'medida', 'valorTotal');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=estado&medida=valorTotal').flush({
      ...porAnio, agrupacion: 'Estado', medida: 'Valor total (COP)', columnas: ['Valor total (COP)'],
      filas: [{ grupo: 'VIGENTE', valores: [1000000] }],
    });
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(vieja.cancelled).toBe(true);
    expect(tabla(el)).toEqual({ encabezados: ['Estado', 'Valor total (COP)'], filas: [['VIGENTE', '1.000.000']] });
  });

  it('cuando no hay interacciones con los filtros lo dice', async () => {
    const { harness, el } = await abrir();

    elegir(el, 'anio', '2024');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.params.toString() === 'agrupacion=anio&medida=interacciones&anio=2024')
      .flush({ ...porAnio, filas: [] });
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(el.querySelector('.sin-resultados')!.textContent).toContain('No hay interacciones con estos filtros');
  });

  it('la opción "Publicar este reporte" solo aparece con la sesión iniciada', async () => {
    const sinSesion = await abrir();
    expect(sinSesion.el.textContent).not.toContain('Publicar este reporte');

    TestBed.inject(Sesion).nombre.set('Servidor demo');
    sinSesion.harness.detectChanges();
    expect(sinSesion.el.textContent).toContain('Publicar este reporte');
  });

  it('con sesión, el formulario de publicar ofrece título, las categorías que da el servidor y descripción', async () => {
    const { harness, el } = await abrir();
    // Sin sesión no se piden las categorías: nadie las va a usar.
    http.expectNone('/api/reportes-publicados/categorias');

    TestBed.inject(Sesion).nombre.set('Servidor demo');
    await harness.fixture.whenStable();
    http.expectOne('/api/reportes-publicados/categorias').flush(['Educación', 'Salud']);
    await harness.fixture.whenStable();
    harness.detectChanges();

    const formulario = el.querySelector<HTMLFormElement>('form.formulario-publicar')!;
    expect(formulario.querySelector<HTMLInputElement>('input[name="titulo"]')!.maxLength).toBe(250);
    expect(Array.from(formulario.querySelectorAll('select[name="categoria"] option')).map((o) => o.textContent!.trim()))
      .toEqual(['Elige una categoría', 'Educación', 'Salud']);
    expect(formulario.querySelector<HTMLTextAreaElement>('textarea[name="descripcion"]')!.maxLength).toBe(2000);
    expect(formulario.querySelector('button[type="submit"]')!.textContent!.trim()).toBe('Publicar');
  });

  it('al publicar, envía el reporte armado con título, categoría y descripción, y confirma con un enlace a Reportes publicados', async () => {
    TestBed.inject(Sesion).nombre.set('Servidor demo');
    const { harness, el } = await abrir();
    http.expectOne('/api/reportes-publicados/categorias').flush(['Educación', 'Salud']);
    elegir(el, 'cruce', 'administracion');
    elegir(el, 'anio', '2025');
    await harness.fixture.whenStable();
    http.expectOne((r) => r.url === '/api/reportes').flush(estadoPorAdministracion);
    await harness.fixture.whenStable();
    harness.detectChanges();

    const formulario = el.querySelector<HTMLFormElement>('form.formulario-publicar')!;
    formulario.querySelector<HTMLInputElement>('input[name="titulo"]')!.value = 'Cooperación en 2025';
    formulario.querySelector<HTMLSelectElement>('select[name="categoria"]')!.value = 'Educación';
    formulario.querySelector<HTMLTextAreaElement>('textarea[name="descripcion"]')!.value = 'Lo que se movilizó.';
    formulario.dispatchEvent(new Event('submit'));

    const publicacion = http.expectOne('/api/interno/reportes-publicados');
    expect(publicacion.request.method).toBe('POST');
    // El reporte que está elegido en la página; el año va como número.
    expect(publicacion.request.body).toEqual({
      titulo: 'Cooperación en 2025',
      categoria: 'Educación',
      descripcion: 'Lo que se movilizó.',
      reporte: { agrupacion: 'anio', cruce: 'administracion', medida: 'interacciones', anio: 2025 },
    });
    publicacion.flush(null, { status: 201, statusText: 'Created' });
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(el.querySelector('.publicar-reporte [role="status"]')!.textContent).toContain('Reporte publicado.');
    expect(enlace(el, 'Ver reportes publicados').getAttribute('href')).toBe('/reportes-publicados');
  });

  it('si el servidor rechaza la publicación, muestra su mensaje en español', async () => {
    TestBed.inject(Sesion).nombre.set('Servidor demo');
    const { harness, el } = await abrir();
    http.expectOne('/api/reportes-publicados/categorias').flush(['Educación']);
    await harness.fixture.whenStable();
    harness.detectChanges();

    el.querySelector<HTMLFormElement>('form.formulario-publicar')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/interno/reportes-publicados').flush(
      { errores: ['El título es obligatorio.', 'La categoría es obligatoria.'] },
      { status: 400, statusText: 'Bad Request' },
    );
    await harness.fixture.whenStable();
    harness.detectChanges();

    const aviso = el.querySelector('.publicar-reporte [role="alert"]')!;
    expect(Array.from(aviso.querySelectorAll('li')).map((li) => li.textContent!.trim()))
      .toEqual(['El título es obligatorio.', 'La categoría es obligatoria.']);
    expect(el.querySelector('.publicar-reporte')!.textContent).not.toContain('Reporte publicado.');
  });

  it('si el servidor falla avisa que no se pudo armar el reporte', async () => {
    const harness = await RouterTestingHarness.create('/reportes');
    http.expectOne('/api/reportes/opciones').flush(opciones);
    http.expectOne((r) => r.url === '/api/reportes').flush('', { status: 500, statusText: 'Error' });
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(harness.routeNativeElement!.querySelector('[role="alert"]')!.textContent)
      .toContain('No se pudo armar el reporte');
  });
});
