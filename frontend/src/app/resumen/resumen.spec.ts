import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Resumen } from './resumen';

describe('Resumen', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Resumen],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const indicadores = {
    totalInteracciones: 50,
    interaccionesVigentes: 16,
    aliados: 47,
    entidades: 22,
    recursosMovilizados: 4800800000,
  };

  const textos = (el: HTMLElement, selector: string) =>
    Array.from(el.querySelectorAll(selector)).map((e) => e.textContent!.trim());

  it('el resumen muestra las cinco tarjetas con su título y su valor', async () => {
    const fixture = TestBed.createComponent(Resumen);
    http.expectOne('/api/indicadores').flush(indicadores);
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    expect(textos(el, '.tarjeta-titulo')).toEqual([
      'Total de interacciones',
      'Interacciones vigentes',
      'Aliados',
      'Entidades',
      'Recursos movilizados (COP)',
    ]);
    expect(textos(el, '.tarjeta-valor')).toEqual(['50', '16', '47', '22', '4.800.800.000']);
  });

  it('muestra los recursos movilizados con separador de miles', async () => {
    const fixture = TestBed.createComponent(Resumen);
    http.expectOne('/api/indicadores').flush({ ...indicadores, recursosMovilizados: 1234567.5 });
    await fixture.whenStable();

    const valores = textos(fixture.nativeElement, '.tarjeta-valor');
    expect(valores[4]).toBe('1.234.567,5');
  });

  it('el resumen muestra las gráficas debajo de las tarjetas', async () => {
    const fixture = TestBed.createComponent(Resumen);
    http.expectOne('/api/indicadores').flush(indicadores);
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    const tarjetas = el.querySelector('.tarjetas')!;
    const graficas = el.querySelector('app-graficas')!;
    expect(graficas).not.toBeNull();
    expect(tarjetas.compareDocumentPosition(graficas) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });
});
