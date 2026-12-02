import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { NavigationEnd, provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { filter, firstValueFrom } from 'rxjs';
import { routes } from './app.routes';

describe('Portal público', () => {
  it('lleva del buscador del inicio al listado filtrado sin pedir sesión', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/');
    const http = TestBed.inject(HttpTestingController);
    const router = TestBed.inject(Router);
    const inicio = harness.routeNativeElement!;
    expect(inicio.querySelector('a[href="/convocatorias"]')?.textContent).toContain('Convocatorias vigentes');
    inicio.querySelector<HTMLInputElement>('input[type="search"]')!.value = 'Bogotá';
    const navegacion = firstValueFrom(router.events.pipe(filter((evento) => evento instanceof NavigationEnd)));
    inicio.querySelector('form')!.dispatchEvent(new Event('submit'));
    await navegacion;
    await harness.fixture.whenStable();

    expect(router.parseUrl(router.url).queryParams['texto']).toBe('Bogotá');
    http.expectOne('/api/interacciones').flush([]);
    http.expectOne((r) => r.url === '/api/interacciones' && r.params.get('texto') === 'Bogotá').flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector<HTMLInputElement>('input[name="texto"]')!.value).toBe('Bogotá');

    await harness.navigateByUrl('/interacciones?texto=2026-0002');
    http.expectOne((r) => r.url === '/api/interacciones' && r.params.get('texto') === '2026-0002').flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector<HTMLInputElement>('input[name="texto"]')!.value).toBe('2026-0002');
    http.verify();
  });
});
