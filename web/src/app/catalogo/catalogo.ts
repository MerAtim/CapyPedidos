import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { CatalogoApi } from '../api/catalogo-api';
import { mensajeDeError } from '../api/errores';
import { Producto } from '../api/modelos';
import { Carrito } from '../carrito/carrito';
import { Sesion } from '../sesion/sesion';
import { NuevoProductoDialogo } from './nuevo-producto-dialogo';

@Component({
  selector: 'app-catalogo',
  imports: [
    CurrencyPipe,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatIconModule,
    MatProgressBarModule,
  ],
  templateUrl: './catalogo.html',
  styleUrl: './catalogo.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Catalogo {
  private readonly api = inject(CatalogoApi);
  private readonly dialogo = inject(MatDialog);
  private readonly avisos = inject(MatSnackBar);
  protected readonly carrito = inject(Carrito);
  protected readonly sesion = inject(Sesion);

  protected readonly productos = signal<Producto[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.listar().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (error) => {
        this.error.set(mensajeDeError(error));
        this.cargando.set(false);
      },
    });
  }

  nuevoProducto(): void {
    this.dialogo
      .open(NuevoProductoDialogo, { width: '480px' })
      .afterClosed()
      .subscribe((creado?: Producto) => {
        if (creado) {
          this.avisos.open(`Agregaste ${creado.nombre} al catálogo`, undefined, { duration: 3000 });
          this.cargar();
        }
      });
  }
}
