import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { CatalogoApi } from '../api/catalogo-api';
import { mensajeDeError } from '../api/errores';
import { Producto } from '../api/modelos';

/** Suma unidades al stock de un producto que ya existe, solo para administradores. */
@Component({
  selector: 'app-reponer-stock-dialogo',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>Reponer {{ producto.nombre }}</h2>
    <form [formGroup]="formulario" (ngSubmit)="guardar()">
      <mat-dialog-content>
        <p class="actual">Hay {{ producto.stock }} en stock.</p>
        <mat-form-field>
          <mat-label>Unidades que llegan</mat-label>
          <input
            matInput
            type="number"
            formControlName="cantidad"
            min="1"
            step="1"
            cdkFocusInitial
          />
          @if (formulario.controls.cantidad.invalid) {
            <mat-error>Un entero mayor que cero</mat-error>
          } @else if (stockFinal(); as total) {
            <mat-hint>Va a quedar en {{ total }}</mat-hint>
          }
        </mat-form-field>
        @if (error(); as mensaje) {
          <p class="error" role="alert">{{ mensaje }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" mat-dialog-close>Cancelar</button>
        <button matButton="filled" type="submit" [disabled]="guardando()">Reponer</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-form-field {
      width: 100%;
    }
    .actual {
      margin-top: 0;
      color: var(--mat-sys-on-surface-variant);
    }
    .error {
      color: var(--mat-sys-error);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReponerStockDialogo {
  private readonly api = inject(CatalogoApi);
  private readonly referencia = inject(MatDialogRef<ReponerStockDialogo, Producto>);
  protected readonly producto = inject<Producto>(MAT_DIALOG_DATA);

  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    cantidad: [
      null as number | null,
      [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)],
    ],
  });

  private readonly cantidad = toSignal(this.formulario.controls.cantidad.valueChanges, {
    initialValue: null,
  });

  /** El stock que va a quedar, para que el administrador lo confirme antes de guardar. */
  protected readonly stockFinal = computed(() => {
    const cantidad = this.cantidad();
    return cantidad && cantidad > 0 ? this.producto.stock + cantidad : null;
  });

  guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    this.error.set(null);
    // El validador ya garantiza que la cantidad tiene valor.
    this.api.reponer(this.producto.id, this.formulario.getRawValue().cantidad!).subscribe({
      next: (actualizado) => this.referencia.close(actualizado),
      error: (error) => {
        this.error.set(mensajeDeError(error));
        this.guardando.set(false);
      },
    });
  }
}
