import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { CLARA, sesionDePrueba } from '../../pruebas/datos';
import { requiereSesion } from './requiere-sesion.guard';
import { Sesion } from './sesion';

function entrar(sesion: ReturnType<typeof sesionDePrueba>) {
  TestBed.configureTestingModule({ providers: [{ provide: Sesion, useValue: sesion }] });
  return TestBed.runInInjectionContext(() =>
    requiereSesion({} as ActivatedRouteSnapshot, { url: '/pedidos' } as RouterStateSnapshot),
  );
}

describe('requiereSesion', () => {
  it('con sesión deja pasar', async () => {
    expect(await entrar(sesionDePrueba(CLARA))).toBe(true);
  });

  it('sin sesión lleva al login y vuelve a la misma página', async () => {
    const sesion = sesionDePrueba(null);

    expect(await entrar(sesion)).toBe(false);
    expect(sesion.iniciarSesion).toHaveBeenCalledWith(`${location.origin}/pedidos`);
  });
});
