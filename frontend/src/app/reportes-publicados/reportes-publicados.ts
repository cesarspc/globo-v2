import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink, UrlTree } from '@angular/router';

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
  imports: [DatePipe, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './reportes-publicados.html',
})
export class ReportesPublicados {
  private readonly http = inject(HttpClient);
  protected readonly categorias = signal<string[]>([]);
  /** La categoría elegida; vacía es "Todas". */
  protected readonly categoria = signal('');
  private readonly router = inject(Router);
  /** Cada reporte con su enlace convertido a una ruta de la aplicación, para abrirlo sin recargar la página. */
  protected readonly reportes = signal<(ReportePublicado & { destino: UrlTree })[]>([]);

  constructor() {
    this.http.get<string[]>('/api/reportes-publicados/categorias').subscribe((c) => this.categorias.set(c));
    effect(() => {
      const categoria = this.categoria();
      const params = categoria ? new HttpParams().set('categoria', categoria) : new HttpParams();
      this.http.get<ReportePublicado[]>('/api/reportes-publicados', { params })
        .subscribe((reportes) =>
          this.reportes.set(reportes.map((r) => ({ ...r, destino: this.router.parseUrl(r.enlace) }))));
    });
  }
}
