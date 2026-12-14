import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ADMIN, CLARA, YERBA, pedido, sesionDePrueba } from '../../pruebas/datos';
import { provideEspanolDeArgentina } from '../localizacion';
import { Sesion } from '../sesion/sesion';
import { INTERVALO_DE_CONSULTA_MS, MisPedidos } from './mis-pedidos';

function crear(sesion = sesionDePrueba(CLARA)) {
  TestBed.configureTestingModule({
    imports: [MisPedidos],
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      provideEspanolDeArgentina(),
      { provide: Sesion, useValue: sesion },
    ],
  });
  const fixture = TestBed.createComponent(MisPedidos);
  const servidor = TestBed.inject(HttpTestingController);
  fixture.detectChanges();
  const pagina = fixture.nativeElement as HTMLElement;
  const responderPedidos = (
    cuerpo: object | null,
    opciones?: { status: number; statusText: string },
  ) => servidor.expectOne('/api/pedidos').flush(cuerpo, opciones);
  const responderNombres = () =>
    servidor.expectOne((p) => p.url === '/api/productos').flush([YERBA]);
  return { fixture, pagina, servidor, responderPedidos, responderNombres };
}

describe('MisPedidos', () => {
  afterEach(() => vi.useRealTimers());

  it('muestra cada pedido con sus productos, el total y el estado', () => {
    const { fixture, pagina, servidor, responderPedidos } = crear();
    responderPedidos([pedido({ estado: 'CONFIRMADO' })]);
    const nombres = servidor.expectOne((p) => p.url === '/api/productos');
    expect(nombres.request.params.get('ids')).toBe(YERBA.id);
    nombres.flush([YERBA]);
    fixture.detectChanges();

    const tarjeta = pagina.querySelector('mat-card')!;
    expect(tarjeta.textContent).toContain('Pedido 7f9c2a10');
    expect(tarjeta.textContent).toContain('14 de diciembre');
    expect(tarjeta.textContent).toContain('2 × Yerba mate');
    expect(tarjeta.textContent).toMatch(/\$\s9\.001,00/);
    expect(tarjeta.querySelector('[role=status]')?.textContent).toContain('Confirmado');
  });

  it('mientras el pedido está pendiente, vuelve a consultar hasta que la saga termina', () => {
    vi.useFakeTimers();
    const { fixture, pagina, servidor, responderPedidos, responderNombres } = crear();
    responderPedidos([pedido()]);
    responderNombres();
    fixture.detectChanges();
    expect(pagina.textContent).toContain('Reservando stock');

    vi.advanceTimersByTime(INTERVALO_DE_CONSULTA_MS);
    responderPedidos([pedido({ estado: 'CONFIRMADO' })]);
    fixture.detectChanges();
    expect(pagina.textContent).toContain('Confirmado');

    // Los nombres ya se conocían: no se vuelven a pedir. Y sin pendientes, no se consulta más.
    vi.advanceTimersByTime(INTERVALO_DE_CONSULTA_MS * 3);
    servidor.expectNone('/api/pedidos');
    servidor.verify();
  });

  it('muestra el motivo del rechazo y no ofrece cancelarlo', () => {
    const { fixture, pagina, responderPedidos, responderNombres } = crear();
    responderPedidos([
      pedido({ estado: 'RECHAZADO', motivoRechazo: 'Stock insuficiente de Yerba mate' }),
    ]);
    responderNombres();
    fixture.detectChanges();

    expect(pagina.querySelector('.motivo')?.textContent).toContain(
      'Stock insuficiente de Yerba mate',
    );
    expect(pagina.textContent).not.toContain('Cancelar pedido');
  });

  it('cancela un pedido y vuelve a cargar la lista', () => {
    const { fixture, pagina, servidor, responderPedidos, responderNombres } = crear();
    responderPedidos([pedido({ estado: 'CONFIRMADO' })]);
    responderNombres();
    fixture.detectChanges();

    [...pagina.querySelectorAll('button')]
      .find((b) => b.textContent?.includes('Cancelar'))!
      .click();
    servidor
      .expectOne(`/api/pedidos/${pedido().id}/cancelacion`)
      .flush(pedido({ estado: 'CANCELADO' }));
    responderPedidos([pedido({ estado: 'CANCELADO' })]);
    fixture.detectChanges();

    expect(pagina.textContent).toContain('Cancelado');
  });

  it('resalta el pedido recién hecho', () => {
    const { fixture, pagina, responderPedidos, responderNombres } = crear();
    fixture.componentRef.setInput('nuevo', pedido().id);
    responderPedidos([pedido({ estado: 'CONFIRMADO' })]);
    responderNombres();
    fixture.detectChanges();

    expect(pagina.querySelector('mat-card')?.classList).toContain('nuevo');
  });

  it('sin pedidos, invita a ir al catálogo', () => {
    const { fixture, pagina, responderPedidos } = crear();
    responderPedidos([]);
    fixture.detectChanges();

    expect(pagina.textContent).toContain('Todavía no hiciste ningún pedido');
  });

  it('si pedidos no responde, avisa', () => {
    const { fixture, pagina, responderPedidos } = crear();
    responderPedidos(null, { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();

    expect(pagina.textContent).toContain('El servicio no responde');
  });

  it('un administrador ve el título de todos los pedidos', () => {
    const { fixture, pagina, responderPedidos } = crear(sesionDePrueba(ADMIN));
    responderPedidos([]);
    fixture.detectChanges();

    expect(pagina.querySelector('h1')?.textContent).toContain('Todos los pedidos');
  });
});
