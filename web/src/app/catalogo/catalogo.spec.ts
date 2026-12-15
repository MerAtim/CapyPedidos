import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ADMIN, CLARA, MATE, YERBA, sesionDePrueba } from '../../pruebas/datos';
import { Carrito } from '../carrito/carrito';
import { provideEspanolDeArgentina } from '../localizacion';
import { Sesion } from '../sesion/sesion';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Catalogo, POCO_STOCK } from './catalogo';
import { ReponerStockDialogo } from './reponer-stock-dialogo';

function crear(sesion = sesionDePrueba(CLARA), dialogo?: { open: unknown }) {
  TestBed.configureTestingModule({
    imports: [Catalogo],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideEspanolDeArgentina(),
      { provide: Sesion, useValue: sesion },
    ],
  });
  if (dialogo) {
    TestBed.overrideProvider(MatDialog, { useValue: dialogo });
  }
  const fixture = TestBed.createComponent(Catalogo);
  const servidor = TestBed.inject(HttpTestingController);
  fixture.detectChanges();
  const pagina = fixture.nativeElement as HTMLElement;
  const responder = (cuerpo: object | null, opciones?: { status: number; statusText: string }) => {
    servidor.expectOne('/api/productos').flush(cuerpo, opciones);
    fixture.detectChanges();
  };
  const boton = (texto: string) =>
    [...pagina.querySelectorAll('button')].find((b) => b.textContent?.includes(texto));
  return { fixture, pagina, responder, boton };
}

describe('Catalogo', () => {
  beforeEach(() => sessionStorage.clear());

  it('muestra cada producto con su precio en pesos y su stock', () => {
    const { pagina, responder } = crear();
    responder([{ ...YERBA, stock: 12 }, MATE]);

    const tarjetas = pagina.querySelectorAll('mat-card');
    expect(tarjetas).toHaveLength(2);
    expect(tarjetas[0].textContent).toContain('Yerba mate');
    expect(tarjetas[0].textContent).toMatch(/\$\s4\.500,50/);
    expect(tarjetas[0].textContent).toContain('12 disponibles');
    expect(tarjetas[1].textContent).toContain('Sin stock');
  });

  it('avisa cuando quedan pocas unidades', () => {
    const { pagina, responder } = crear();
    responder([
      { ...YERBA, stock: POCO_STOCK },
      { ...YERBA, id: 'otra', stock: 1 },
    ]);

    // El texto del chip incluye el nombre del ícono, que es decorativo: se mira solo el final.
    const avisos = [...pagina.querySelectorAll('.poco-stock')].map((c) => c.textContent?.trim());
    expect(avisos[0]).toMatch(new RegExp(`Quedan ${POCO_STOCK}$`));
    expect(avisos[1]).toMatch(/Queda 1$/);
  });

  it('un administrador gestiona el catálogo pero no agrega al carrito', () => {
    const { pagina, responder, boton } = crear(sesionDePrueba(ADMIN));
    responder([YERBA]);

    expect(boton('Agregar')).toBeUndefined();
    expect(pagina.textContent).toContain('reponé su stock');
  });

  it('solo un administrador ve el botón para reponer', () => {
    const cliente = crear(sesionDePrueba(CLARA));
    cliente.responder([YERBA]);
    expect(cliente.boton('Reponer')).toBeUndefined();

    TestBed.resetTestingModule();
    const admin = crear(sesionDePrueba(ADMIN));
    admin.responder([YERBA]);
    expect(admin.boton('Reponer')).toBeDefined();
  });

  it('al reponer, actualiza el stock de la tarjeta sin volver a pedir el catálogo', () => {
    const dialogo = { open: vi.fn(() => ({ afterClosed: () => of({ ...MATE, stock: 20 }) })) };
    const { pagina, fixture, responder, boton } = crear(sesionDePrueba(ADMIN), dialogo);
    responder([MATE]);

    boton('Reponer')?.click();
    fixture.detectChanges();

    expect(dialogo.open).toHaveBeenCalledWith(
      ReponerStockDialogo,
      expect.objectContaining({ data: MATE }),
    );
    expect(pagina.textContent).toContain('20 disponibles');
    TestBed.inject(HttpTestingController).verify();
  });

  it('si el alta choca con un producto existente, abre la reposición de ese producto', () => {
    const resultados = [of({ tipo: 'reponer', id: MATE.id }), of(undefined)];
    const dialogo = { open: vi.fn(() => ({ afterClosed: () => resultados.shift()! })) };
    const { fixture, responder, boton } = crear(sesionDePrueba(ADMIN), dialogo);
    responder([YERBA, MATE]);

    boton('Nuevo producto')?.click();
    fixture.detectChanges();

    expect(dialogo.open).toHaveBeenLastCalledWith(
      ReponerStockDialogo,
      expect.objectContaining({ data: MATE }),
    );
  });

  it('no deja agregar un producto sin stock', () => {
    const { pagina, responder } = crear();
    responder([MATE]);

    expect(pagina.querySelector<HTMLButtonElement>('mat-card-actions button')?.disabled).toBe(true);
  });

  it('agrega al carrito y después muestra la cantidad', () => {
    const { pagina, fixture, responder, boton } = crear();
    responder([YERBA]);

    boton('Agregar')?.click();
    fixture.detectChanges();

    expect(TestBed.inject(Carrito).cantidadDe(YERBA.id)).toBe(1);
    expect(pagina.querySelector('.cantidad')?.textContent).toContain('1');
  });

  it('si el catálogo no responde, avisa y deja reintentar', () => {
    const { pagina, responder, boton } = crear();
    responder(null, { status: 503, statusText: 'Service Unavailable' });

    expect(pagina.textContent).toContain('El servicio no responde');
    boton('Reintentar')?.click();
    responder([YERBA]);
    expect(pagina.textContent).toContain('Yerba mate');
  });

  it('sin productos, lo dice', () => {
    const { pagina, responder } = crear();
    responder([]);

    expect(pagina.textContent).toContain('Todavía no hay productos');
  });

  it('solo un administrador ve el botón para crear productos', () => {
    const cliente = crear(sesionDePrueba(CLARA));
    cliente.responder([]);
    expect(cliente.boton('Nuevo producto')).toBeUndefined();

    TestBed.resetTestingModule();
    const admin = crear(sesionDePrueba(ADMIN));
    admin.responder([]);
    expect(admin.boton('Nuevo producto')).toBeDefined();
  });
});
