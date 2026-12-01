import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ListaEntidades } from './lista-entidades';

describe('ListaEntidades', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ListaEntidades],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const entidad = (nombre: string, sector = 'Ambiente', interacciones = 1) => ({ nombre, sector, interacciones });

  const elegirFiltro = (el: HTMLElement, nombre: string, valor: string) => {
    const select = el.querySelector<HTMLSelectElement>(`select[name=${nombre}]`)!;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  };
  const escribirYBuscar = (el: HTMLElement, texto: string) => {
    el.querySelector<HTMLInputElement>('input[name=texto]')!.value = texto;
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
  };
  const nombresVisibles = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('tr[mat-row] .mat-column-nombre')).map((c) => c.textContent!.trim());
  const opciones = (el: HTMLElement, nombre: string) =>
    Array.from(el.querySelectorAll<HTMLOptionElement>(`select[name=${nombre}] option`)).map((o) => o.textContent!.trim());

  it('muestra los encabezados en español y una fila por cada entidad recibida', async () => {
    const fixture = TestBed.createComponent(ListaEntidades);
    http
      .expectOne('/api/entidades')
      .flush([entidad('Secretaría Distrital de Ambiente', 'Ambiente', 6), entidad('Instituto Distrital de Turismo', 'Turismo', 2)]);
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    expect(Array.from(el.querySelectorAll('th')).map((th) => th.textContent!.trim())).toEqual([
      'Nombre',
      'Sector',
      'Interacciones',
    ]);
    const filas = el.querySelectorAll('tr[mat-row]');
    expect(filas.length).toBe(2);
    const celda = (fila: number, columna: string) => filas[fila].querySelector(`.mat-column-${columna}`)!.textContent!.trim();
    expect(celda(0, 'nombre')).toBe('Secretaría Distrital de Ambiente');
    expect(celda(0, 'sector')).toBe('Ambiente');
    expect(celda(0, 'interacciones')).toBe('6');
    expect(celda(1, 'nombre')).toBe('Instituto Distrital de Turismo');
  });

  it('al elegir un sector, pide al servidor ese filtro y muestra solo lo que devuelve', async () => {
    const secretaria = entidad('Secretaría Distrital de Ambiente', 'Ambiente');
    const fixture = TestBed.createComponent(ListaEntidades);
    http.expectOne('/api/entidades').flush([entidad('Instituto Distrital de Turismo', 'Turismo'), secretaria]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    expect(opciones(el, 'sector')).toEqual(['Todos', 'Ambiente', 'Turismo']);

    elegirFiltro(el, 'sector', 'Ambiente');
    http.expectOne((r) => r.url === '/api/entidades' && r.params.toString() === 'sector=Ambiente').flush([secretaria]);
    await fixture.whenStable();

    expect(nombresVisibles(el)).toEqual(['Secretaría Distrital de Ambiente']);
  });

  it('al buscar un texto, lo envía junto con el sector y muestra solo lo que devuelve', async () => {
    const secretaria = entidad('Secretaría Distrital de Ambiente', 'Ambiente');
    const fixture = TestBed.createComponent(ListaEntidades);
    http.expectOne('/api/entidades').flush([secretaria, entidad('Instituto Distrital de Turismo', 'Turismo')]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    elegirFiltro(el, 'sector', 'Ambiente');
    http.expectOne((r) => r.params.toString() === 'sector=Ambiente').flush([secretaria]);
    await fixture.whenStable();

    escribirYBuscar(el, 'secretar');
    http
      .expectOne((r) => r.params.get('sector') === 'Ambiente' && r.params.get('texto') === 'secretar' && r.params.keys().length === 2)
      .flush([secretaria]);
    await fixture.whenStable();

    expect(nombresVisibles(el)).toEqual(['Secretaría Distrital de Ambiente']);
  });

  it('muestra "No se encontraron entidades" cuando no hay resultados, y no lo muestra mientras carga ni cuando hay resultados', async () => {
    const fixture = TestBed.createComponent(ListaEntidades);
    const el: HTMLElement = fixture.nativeElement;
    const mensaje = () => el.querySelector('.sin-resultados');

    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // todavía carga

    http.expectOne('/api/entidades').flush([entidad('Secretaría Distrital de Ambiente')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados

    escribirYBuscar(el, 'sin-coincidencias');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando
    http.expectOne((r) => r.params.get('texto') === 'sin-coincidencias').flush([]);
    await fixture.whenStable();
    expect(mensaje()!.textContent).toContain('No se encontraron entidades');

    escribirYBuscar(el, 'otro-texto');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando otra vez
    http.expectOne((r) => r.params.get('texto') === 'otro-texto').flush([entidad('Secretaría Distrital de Ambiente')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados otra vez
  });
});
