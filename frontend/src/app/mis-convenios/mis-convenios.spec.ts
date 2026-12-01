import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MisConvenios } from './mis-convenios';

describe('MisConvenios', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MisConvenios],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  async function buscar(nombre: string) {
    const fixture = TestBed.createComponent(MisConvenios);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector<HTMLInputElement>('input[name="nombre"]')!.value = nombre;
    el.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    return { fixture, el };
  }

  const pedidoDe = (nombre: string) =>
    http.expectOne((r) => r.url === '/api/interacciones' && r.params.get('aliado') === nombre);

  it('al buscar un nombre muestra sus interacciones con código, nombre, tipo de colaboración, instrumento, estado, fechas, entidades y valor total', async () => {
    const { fixture, el } = await buscar('c40');

    pedidoDe('c40').flush([
      {
        codigo: '2024-0002',
        nombre: 'Red de ciudades por el clima',
        tipoColaboracion: 'ALIANZAS',
        tipoInstrumento: 'Convenio',
        estado: 'VIGENTE',
        fechaInicio: '2024-03-09',
        fechaFinalizacion: '2026-06-13',
        valorTotal: 1500000,
        aliados: [{ nombre: 'C40 Grupi de Liderazgo Climático' }],
        entidades: [
          { nombre: 'Secretaría Distrital de Ambiente', sector: 'Ambiente' },
          { nombre: 'Secretaría Distrital de Movilidad', sector: 'Movilidad' },
        ],
      },
    ]);
    await fixture.whenStable();

    const encabezados = Array.from(el.querySelectorAll('.tabla-convenios th')).map((th) => th.textContent!.trim());
    expect(encabezados).toEqual([
      'Código',
      'Nombre',
      'Tipo de colaboración',
      'Instrumento',
      'Estado',
      'Fecha de inicio',
      'Fecha de finalización',
      'Entidades',
      'Valor total (COP)',
    ]);
    const fila = Array.from(el.querySelectorAll('.tabla-convenios tbody td')).map((td) => td.textContent!.trim());
    expect(fila).toEqual([
      '2024-0002',
      'Red de ciudades por el clima',
      'ALIANZAS',
      'Convenio',
      'VIGENTE',
      '2024-03-09',
      '2026-06-13',
      'Secretaría Distrital de Ambiente, Secretaría Distrital de Movilidad',
      '1.500.000',
    ]);
    expect(el.querySelector('.sin-resultados')).toBeNull();
  });

  it('un nombre sin coincidencias muestra "No encontramos interacciones con ese nombre"', async () => {
    const { fixture, el } = await buscar('unicef');

    pedidoDe('unicef').flush([]);
    await fixture.whenStable();

    expect(el.querySelector('.sin-resultados')!.textContent).toContain('No encontramos interacciones con ese nombre');
    expect(el.querySelector('.tabla-convenios')).toBeNull();
  });

  it('no consulta nada mientras el nombre está vacío', async () => {
    const { fixture, el } = await buscar('   ');
    await fixture.whenStable();

    http.expectNone('/api/interacciones');
    expect(el.querySelector('.sin-resultados')).toBeNull();
    expect(el.querySelector('.tabla-convenios')).toBeNull();
  });
});
