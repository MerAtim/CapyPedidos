import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MATE } from '../../pruebas/datos';
import { ReponerStockDialogo } from './reponer-stock-dialogo';

function crear() {
  const referencia = { close: vi.fn() };
  TestBed.configureTestingModule({
    imports: [ReponerStockDialogo],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MatDialogRef, useValue: referencia },
      { provide: MAT_DIALOG_DATA, useValue: { ...MATE, stock: 2 } },
    ],
  });
  const fixture = TestBed.createComponent(ReponerStockDialogo);
  fixture.detectChanges();
  const pagina = fixture.nativeElement as HTMLElement;
  const escribir = (valor: string) => {
    const campo = pagina.querySelector<HTMLInputElement>('[formControlName=cantidad]')!;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  };
  const guardar = () => {
    pagina.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };
  return {
    fixture,
    pagina,
    escribir,
    guardar,
    referencia,
    servidor: TestBed.inject(HttpTestingController),
  };
}

describe('ReponerStockDialogo', () => {
  it('muestra el stock actual y cuánto va a quedar', () => {
    const { pagina, escribir } = crear();
    expect(pagina.textContent).toContain('Reponer Mate de calabaza');
    expect(pagina.textContent).toContain('Hay 2 en stock.');

    escribir('10');

    expect(pagina.textContent).toContain('Va a quedar en 12');
  });

  it('repone y cierra con el producto actualizado', () => {
    const { escribir, guardar, referencia, servidor } = crear();
    escribir('10');

    guardar();
    const peticion = servidor.expectOne(`/api/productos/${MATE.id}/reposiciones`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ cantidad: 10 });
    peticion.flush({ ...MATE, stock: 12 });

    expect(referencia.close).toHaveBeenCalledWith({ ...MATE, stock: 12 });
  });

  it.each(['0', '-3', '1.5'])('no manda nada con %s unidades', (valor) => {
    const { pagina, escribir, guardar, servidor } = crear();
    escribir(valor);

    guardar();

    servidor.expectNone(`/api/productos/${MATE.id}/reposiciones`);
    expect(pagina.textContent).toContain('Un entero mayor que cero');
  });

  it('si falla, lo avisa y no cierra', () => {
    const { pagina, fixture, escribir, guardar, referencia, servidor } = crear();
    escribir('5');

    guardar();
    servidor
      .expectOne(`/api/productos/${MATE.id}/reposiciones`)
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();

    expect(pagina.textContent).toContain('El servicio no responde');
    expect(referencia.close).not.toHaveBeenCalled();
  });
});
