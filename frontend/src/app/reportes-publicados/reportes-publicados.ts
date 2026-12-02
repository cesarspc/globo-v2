import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink, UrlTree } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';
import { Grafica } from '../graficas/dibujante-de-graficas';
import { PaginacionLocal } from '../compartido/paginacion';
import { Paginador } from '../compartido/paginador';
import { GraficaDeReporte } from '../reportes/grafica-de-reporte';
import { DatosTablaReporte, TablaDeReporte } from '../reportes/tabla-de-reporte';

interface FotoPublicada extends DatosTablaReporte {
  titulo: string;
  categoria: string;
  medida: string;
  fecha: string;
  grafica: Grafica['tipo'];
  avisoGrafica: string | null;
}

interface ReportePublicado {
  titulo: string;
  categoria: string;
  descripcion: string | null;
  fecha: string;
  enlace: string;
}

/** Los reportes que publican los servidores públicos, para que la ciudadanía los consulte por categoría. */
@Component({
  selector: 'app-reportes-publicados',
  imports: [DatePipe, MatFormFieldModule, MatInputModule, RouterLink, TablaDeReporte, GraficaDeReporte, Paginador],
  templateUrl: './reportes-publicados.html',
})
export class ReportesPublicados {
  private readonly http = inject(HttpClient);
  protected readonly categorias = signal<string[]>([]);
  /** La categoría elegida; vacía es "Todas". */
  protected readonly categoria = signal('');
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  protected readonly snapshot = toSignal(this.ruta.queryParamMap.pipe(
    map((parametros) => ({ id: parametros.get('publicado'), grafica: parametros.get('grafica') })),
    distinctUntilChanged((a, b) => a.id === b.id && a.grafica === b.grafica),
    switchMap(({ id, grafica }) => {
      if (id === null) return of({ estado: 'catalogo' as const });
      if (!/^\d{1,9}$/.test(id)) return of({ estado: 'error' as const });
      return this.http.get<FotoPublicada>('/api/reportes-publicados/' + id, { params: grafica ? { grafica } : {} }).pipe(
        map((foto) => ({ estado: 'listo' as const, foto })),
        startWith({ estado: 'cargando' as const }),
        catchError(() => of({ estado: 'error' as const })),
      );
    }),
  ), { initialValue: { estado: 'catalogo' as const } });
  /** Cada reporte con su enlace convertido a una ruta de la aplicación, para abrirlo sin recargar la página. */
  protected readonly reportes = signal<(ReportePublicado & { destino: UrlTree })[]>([]);
  protected readonly paginacion = new PaginacionLocal(this.reportes);

  constructor() {
    this.http.get<string[]>('/api/reportes-publicados/categorias').subscribe((c) => this.categorias.set(c));
    effect((limpiar) => {
      const categoria = this.categoria();
      const params = categoria ? new HttpParams().set('categoria', categoria) : new HttpParams();
      const peticion = this.http.get<ReportePublicado[]>('/api/reportes-publicados', { params })
        .subscribe((reportes) =>
          this.reportes.set(reportes.map((r) => ({ ...r, destino: this.router.parseUrl(r.enlace) }))));
      limpiar(() => peticion.unsubscribe());
    });
  }

  protected filtrar(categoria: string): void {
    this.paginacion.cambiar(0);
    this.categoria.set(categoria);
  }
}
