import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';

describe('Portal público', () => {
  it('muestra el enlace "Iniciar sesión"', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/');
    TestBed.inject(HttpTestingController).expectOne('/api/interacciones').flush([]);
    await harness.fixture.whenStable();

    const enlace = harness.routeNativeElement!.querySelector('a[href="/login"]');
    expect(enlace!.textContent).toContain('Iniciar sesión');
  });
});
