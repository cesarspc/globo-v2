import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';

describe('Ruta de cooperación', () => {
  afterEach(() => sessionStorage.removeItem('globo.nombre'));

  it('abre una prioridad enlazada, ofrece fuentes y retira el resultado anterior al cambiar', async () => {
    sessionStorage.setItem('globo.nombre', 'Servidor de prueba');
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/interno/ruta-cooperacion?ods=2');
    const http = TestBed.inject(HttpTestingController);
    const objetivos = ['1. Fin de la pobreza', '2. Hambre cero'];
    http.expectOne('/api/interno/ruta-cooperacion?ods=2').flush({
      objetivos, objetivo: objetivos[1], aliados: [{ nombre: 'Banco de prueba', pais: 'COLOMBIA', antecedentes: 1,
        evidencias: [{ codigo: '2026-0001', nombre: 'Proyecto alimentario', entidad: 'Entidad de prueba',
          inicio: '2026-01-01', estado: 'TERMINADO' }] }],
    });
    harness.detectChanges();
    const el = harness.routeNativeElement!;
    expect(el.querySelector('select')?.value).toBe('2');
    expect(el.querySelector('a[href="/interacciones?texto=2026-0001"]')).toBeTruthy();
    el.querySelector<HTMLButtonElement>('.evidencia button')!.click();
    harness.detectChanges();
    const mensaje = el.querySelector('textarea')!.value;
    expect(mensaje).toContain('Equipo de Entidad de prueba');
    expect(mensaje).toContain('/interacciones?texto=2026-0001');
    await harness.navigateByUrl('/interno/ruta-cooperacion?ods=1');
    expect(el.textContent).not.toContain('Banco de prueba');
    http.expectOne('/api/interno/ruta-cooperacion?ods=1').flush({}, { status: 503, statusText: 'Service Unavailable' });
    harness.detectChanges();
    el.querySelector<HTMLButtonElement>('.estado-ruta button')!.click();
    http.expectOne('/api/interno/ruta-cooperacion?ods=1').flush({ objetivos, objetivo: objetivos[0], aliados: [] });
    harness.detectChanges();
    expect(el.textContent).toContain('Faltan antecedentes');
    http.verify();
  });
});
