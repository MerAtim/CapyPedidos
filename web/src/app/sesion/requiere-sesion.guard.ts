import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import { Sesion } from './sesion';

/** Para entrar a "Mis pedidos" hay que iniciar sesión: si no la hay, lleva al login de Keycloak. */
export const requiereSesion: CanActivateFn = async (_ruta, estado) => {
  const sesion = inject(Sesion);
  if (sesion.iniciada()) {
    return true;
  }
  await sesion.iniciarSesion(`${location.origin}${estado.url}`);
  return false;
};
