import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Temas } from './temas';

describe('Temas', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Temas],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const datos = {
    temas: [
      { programa: '3.22. Bogotá, una ciudad de puertas abiertas al mundo', interacciones: 22, aliados: 23 },
      { programa: '2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural', interacciones: 6, aliados: 9 },
      { programa: 'Sistema Distrital de Cuidado', interacciones: 1, aliados: 1 },
    ],
  };

  async function abrir() {
    const fixture = TestBed.createComponent(Temas);
    http.expectOne('/api/temas').flush(datos);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('muestra los temas con sus interacciones y aliados, de más a menos', async () => {
    const { el } = await abrir();

    const encabezados = Array.from(el.querySelectorAll('.tabla-temas th')).map((th) => th.textContent!.trim());
    expect(encabezados).toEqual(['Tema', 'Interacciones', 'Aliados']);
    const filas = Array.from(el.querySelectorAll('.tabla-temas tbody tr')).map((tr) =>
      Array.from(tr.querySelectorAll('td')).map((td) => td.textContent!.trim()),
    );
    expect(filas).toEqual([
      ['3.22. Bogotá, una ciudad de puertas abiertas al mundo', '22', '23'],
      ['2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural', '6', '9'],
      ['Sistema Distrital de Cuidado', '1', '1'],
    ]);
    expect(el.querySelector('.interacciones-del-tema')).toBeNull();
  });

  it('al abrir un tema muestra sus interacciones con código, nombre, aliados y estado', async () => {
    const { fixture, el } = await abrir();

    const boton = Array.from(el.querySelectorAll<HTMLButtonElement>('.tabla-temas button')).find((b) =>
      b.textContent!.includes('Sistema Distrital de Cuidado'),
    )!;
    boton.click();
    const peticion = http.expectOne(
      (r) => r.url === '/api/interacciones' && r.params.get('programa') === 'Sistema Distrital de Cuidado',
    );
    peticion.flush([
      {
        codigo: '2025-0007',
        nombre: 'Cuidado en Medellín',
        estado: 'VIGENTE',
        aliados: [{ nombre: 'Alcaldía de Medellín' }, { nombre: 'ONU Mujeres' }],
      },
    ]);
    await fixture.whenStable();

    const bloque = el.querySelector('.interacciones-del-tema')!;
    expect(bloque.textContent).toContain('Sistema Distrital de Cuidado');
    const encabezados = Array.from(bloque.querySelectorAll('th')).map((th) => th.textContent!.trim());
    expect(encabezados).toEqual(['Código', 'Nombre', 'Aliados', 'Estado']);
    const filas = Array.from(bloque.querySelectorAll('tbody tr')).map((tr) =>
      Array.from(tr.querySelectorAll('td')).map((td) => td.textContent!.trim()),
    );
    expect(filas).toEqual([['2025-0007', 'Cuidado en Medellín', 'Alcaldía de Medellín, ONU Mujeres', 'VIGENTE']]);
  });
});
