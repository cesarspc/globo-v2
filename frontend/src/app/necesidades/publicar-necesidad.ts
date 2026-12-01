import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-publicar-necesidad',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './publicar-necesidad.html',
})
export class PublicarNecesidad {
  private readonly http = inject(HttpClient);
  protected readonly publicando = signal(false);
  protected readonly publicada = signal(false);
  protected readonly error = signal('');
  protected readonly formulario = new FormGroup({
    titulo: new FormControl('', { nonNullable: true }),
    descripcion: new FormControl('', { nonNullable: true }),
    contacto: new FormControl('', { nonNullable: true }),
  });

  protected publicar(): void {
    if (this.publicando()) return;

    this.publicada.set(false);
    const valores = this.formulario.getRawValue();
    const titulo = valores.titulo.trim();
    const descripcion = valores.descripcion.trim();
    const contacto = valores.contacto.trim();
    if (!titulo || !descripcion) {
      this.error.set('Escribe el título y la descripción de la necesidad.');
      return;
    }

    this.error.set('');
    this.publicando.set(true);
    this.http.post<void>('/api/interno/necesidades', { titulo, descripcion, contacto }).subscribe({
      next: () => {
        this.formulario.reset();
        this.publicando.set(false);
        this.publicada.set(true);
      },
      error: (respuesta: HttpErrorResponse) => {
        this.publicando.set(false);
        this.error.set(respuesta.error?.mensaje ?? 'No se pudo publicar la necesidad. Intenta de nuevo.');
      },
    });
  }
}
