import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { Router } from '@angular/router';
import { mensajeDeError } from '../api/errores';
import { PedidosApi } from '../api/pedidos-api';
import { Sesion } from '../sesion/sesion';
import { Carrito } from './carrito';

/** El carrito, en un panel lateral: revisar las cantidades y confirmar el pedido. */
@Component({
  selector: 'app-panel-carrito',
  imports: [CurrencyPipe, MatButtonModule, MatDividerModule, MatIconModule, MatListModule],
  templateUrl: './panel-carrito.html',
  styleUrl: './panel-carrito.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PanelCarrito {
  private readonly pedidos = inject(PedidosApi);
  private readonly router = inject(Router);
  protected readonly carrito = inject(Carrito);
  protected readonly sesion = inject(Sesion);

  readonly cerrar = output<void>();

  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Sin sesión, primero va al login; al volver, el carrito sigue guardado. */
  async confirmar(): Promise<void> {
    if (!this.sesion.iniciada()) {
      await this.sesion.iniciarSesion();
      return;
    }
    this.enviando.set(true);
    this.error.set(null);
    this.pedidos.crear(this.carrito.items()).subscribe({
      next: (pedido) => {
        this.enviando.set(false);
        this.carrito.vaciar();
        this.cerrar.emit();
        this.router.navigate(['/pedidos'], { queryParams: { nuevo: pedido.id } });
      },
      error: (error) => {
        this.enviando.set(false);
        this.error.set(mensajeDeError(error));
      },
    });
  }
}
