import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ListaAliados } from './lista-aliados';

describe('ListaAliados', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ListaAliados],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const aliado = (nombre: string, pais = 'JAPON', naturaleza = 'GOBIERNO NACIONAL', interacciones = 1) => ({
    nombre,
    pais,
    naturaleza,
    interacciones,
  });

  it('muestra los encabezados en español y una fila por cada aliado recibido', async () => {
    const fixture = TestBed.createComponent(ListaAliados);
    http
      .expectOne('/api/aliados')
      .flush([
        aliado('JICA Oficina de Colaboración Global del Japón', 'JAPON', 'GOBIERNO NACIONAL', 3),
        aliado('Air Canade', 'CANADA', 'EMPRESA', 1),
      ]);
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    const encabezados = Array.from(el.querySelectorAll('th')).map((th) => th.textContent!.trim());
    expect(encabezados).toEqual(['Nombre', 'País', 'Naturaleza', 'Interacciones']);

    const filas = el.querySelectorAll('tr[mat-row]');
    expect(filas.length).toBe(2);
    const celda = (fila: number, columna: string) => filas[fila].querySelector(`.mat-column-${columna}`)!.textContent!.trim();
    expect(celda(0, 'nombre')).toBe('JICA Oficina de Colaboración Global del Japón');
    expect(celda(0, 'pais')).toBe('JAPON');
    expect(celda(0, 'naturaleza')).toBe('GOBIERNO NACIONAL');
    expect(celda(0, 'interacciones')).toBe('3');
    expect(celda(1, 'nombre')).toBe('Air Canade');
  });

  // Ayudantes de las pruebas de filtros y búsqueda.
  const elegirFiltro = (el: HTMLElement, nombre: string, valor: string) => {
    const select = el.querySelector<HTMLSelectElement>(`select[name=${nombre}]`)!;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  };
  const nombresVisibles = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('tr[mat-row] .mat-column-nombre')).map((c) => c.textContent!.trim());
  const opciones = (el: HTMLElement, nombre: string) =>
    Array.from(el.querySelectorAll<HTMLOptionElement>(`select[name=${nombre}] option`)).map((o) => o.textContent!.trim());

  it('al elegir país o naturaleza, pide al servidor esos filtros y muestra solo lo que devuelve', async () => {
    const jica = aliado('JICA', 'JAPON', 'GOBIERNO NACIONAL');
    const aire = aliado('Air Canade', 'CANADA', 'EMPRESA');
    const fixture = TestBed.createComponent(ListaAliados);
    http.expectOne('/api/aliados').flush([aire, jica]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(opciones(el, 'pais')).toEqual(['Todos', 'CANADA', 'JAPON']);
    expect(opciones(el, 'naturaleza')).toEqual(['Todas', 'EMPRESA', 'GOBIERNO NACIONAL']);

    elegirFiltro(el, 'pais', 'JAPON');
    http.expectOne((r) => r.url === '/api/aliados' && r.params.toString() === 'pais=JAPON').flush([jica]);
    await fixture.whenStable();
    expect(nombresVisibles(el)).toEqual(['JICA']);

    elegirFiltro(el, 'naturaleza', 'EMPRESA');
    http
      .expectOne((r) => r.params.get('pais') === 'JAPON' && r.params.get('naturaleza') === 'EMPRESA' && r.params.keys().length === 2)
      .flush([]);
    await fixture.whenStable();
    expect(nombresVisibles(el)).toEqual([]);
  });

  const escribirYBuscar = (el: HTMLElement, texto: string) => {
    el.querySelector<HTMLInputElement>('input[name=texto]')!.value = texto;
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
  };

  it('al buscar un texto, lo envía junto con los filtros y muestra solo lo que devuelve', async () => {
    const jica = aliado('JICA', 'JAPON', 'GOBIERNO NACIONAL');
    const fixture = TestBed.createComponent(ListaAliados);
    http.expectOne('/api/aliados').flush([jica, aliado('Air Canade', 'CANADA', 'EMPRESA')]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    elegirFiltro(el, 'pais', 'JAPON');
    http.expectOne((r) => r.params.toString() === 'pais=JAPON').flush([jica]);
    await fixture.whenStable();

    escribirYBuscar(el, 'jica');
    http
      .expectOne((r) => r.params.get('pais') === 'JAPON' && r.params.get('texto') === 'jica' && r.params.keys().length === 2)
      .flush([jica]);
    await fixture.whenStable();

    expect(nombresVisibles(el)).toEqual(['JICA']);
  });

  it('muestra "No se encontraron aliados" cuando no hay resultados, y no lo muestra mientras carga ni cuando hay resultados', async () => {
    const fixture = TestBed.createComponent(ListaAliados);
    const el: HTMLElement = fixture.nativeElement;
    const mensaje = () => el.querySelector('.sin-resultados');

    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // todavía carga

    http.expectOne('/api/aliados').flush([aliado('JICA')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados

    escribirYBuscar(el, 'sin-coincidencias');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando
    http.expectOne((r) => r.params.get('texto') === 'sin-coincidencias').flush([]);
    await fixture.whenStable();
    expect(mensaje()!.textContent).toContain('No se encontraron aliados');

    escribirYBuscar(el, 'otro-texto');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando otra vez
    http.expectOne((r) => r.params.get('texto') === 'otro-texto').flush([aliado('JICA')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados otra vez
  });
});
