import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ADMIN, CLARA, MATE, YERBA, sesionDePrueba } from '../../pruebas/datos';
import { Carrito } from '../carrito/carrito';
import { provideEspanolDeArgentina } from '../localizacion';
import { Sesion } from '../sesion/sesion';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Subject } from 'rxjs';
import { Producto } from '../api/modelos';
import { Catalogo, POCO_STOCK } from './catalogo';
import { ProductoDialogo } from './producto-dialogo';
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
  const responder = (
    cuerpo: object | null,
    opciones?: { status: number; statusText: string },
    dadosDeBaja: Producto[] = [],
  ) => {
    servidor.expectOne('/api/productos').flush(cuerpo, opciones);
    // Solo un administrador pide los dados de baja.
    servidor.match('/api/productos/dados-de-baja').forEach((r) => r.flush(dadosDeBaja));
    fixture.detectChanges();
  };
  const boton = (texto: string) =>
    [...pagina.querySelectorAll('button')].find((b) => b.textContent?.includes(texto));
  return { fixture, pagina, responder, boton, servidor };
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

  it('un cliente no pide los productos dados de baja', () => {
    const { servidor, responder } = crear(sesionDePrueba(CLARA));
    responder([YERBA]);

    servidor.expectNone('/api/productos/dados-de-baja');
  });

  it('un administrador ve los dados de baja y los reactiva', () => {
    const { pagina, fixture, responder, servidor } = crear(sesionDePrueba(ADMIN));
    responder([YERBA], undefined, [{ ...MATE, activo: false }]);

    const seccion = pagina.querySelector('.dados-de-baja')!;
    expect(seccion.textContent).toContain('Mate de calabaza');
    [...seccion.querySelectorAll('button')]
      .find((b) => b.textContent?.includes('Reactivar'))!
      .click();
    const peticion = servidor.expectOne(`/api/productos/${MATE.id}/baja`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(MATE);
    fixture.detectChanges();

    expect(pagina.querySelector('.dados-de-baja')).toBeNull();
    expect(pagina.querySelectorAll('.grilla mat-card')).toHaveLength(2);
  });

  it('al dar de baja, saca la tarjeta y deja deshacerlo desde el aviso', () => {
    const accion = new Subject<void>();
    const { pagina, fixture, responder, servidor } = crear(sesionDePrueba(ADMIN));
    const avisos = TestBed.inject(MatSnackBar);
    const abrir = vi.spyOn(avisos, 'open').mockReturnValue({ onAction: () => accion } as never);
    responder([YERBA, MATE]);

    fixture.componentInstance.darDeBaja(YERBA);
    servidor.expectOne(`/api/productos/${YERBA.id}/baja`).flush({ ...YERBA, activo: false });
    fixture.detectChanges();

    expect(pagina.querySelector('.grilla')?.textContent).not.toContain('Yerba mate');
    expect(pagina.querySelector('.dados-de-baja')?.textContent).toContain('Yerba mate');
    expect(abrir).toHaveBeenCalledWith('Diste de baja Yerba mate', 'Deshacer', expect.anything());

    accion.next();
    servidor.expectOne(`/api/productos/${YERBA.id}/baja`).flush(YERBA);
    fixture.detectChanges();

    expect(pagina.querySelector('.grilla')?.textContent).toContain('Yerba mate');
    expect(pagina.querySelector('.dados-de-baja')).toBeNull();
  });

  it('al editar, actualiza la tarjeta con lo que guardó', () => {
    const dialogo = {
      open: vi.fn(() => ({
        afterClosed: () =>
          of({ tipo: 'guardado', producto: { ...YERBA, nombre: 'Yerba mate suave' } }),
      })),
    };
    const { pagina, fixture, responder } = crear(sesionDePrueba(ADMIN), dialogo);
    responder([YERBA]);

    fixture.componentInstance.editar(YERBA);
    fixture.detectChanges();

    expect(dialogo.open).toHaveBeenCalledWith(
      ProductoDialogo,
      expect.objectContaining({ data: YERBA }),
    );
    expect(pagina.textContent).toContain('Yerba mate suave');
  });

  it('si el alta choca con un producto dado de baja, lo reactiva', () => {
    const dialogo = {
      open: vi.fn(() => ({ afterClosed: () => of({ tipo: 'reactivar', id: MATE.id }) })),
    };
    const { fixture, responder, servidor, boton } = crear(sesionDePrueba(ADMIN), dialogo);
    responder([YERBA], undefined, [{ ...MATE, activo: false }]);

    boton('Nuevo producto')?.click();
    fixture.detectChanges();

    expect(servidor.expectOne(`/api/productos/${MATE.id}/baja`).request.method).toBe('DELETE');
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
