import { DOCUMENT, Injectable, computed, effect, inject, signal } from '@angular/core';

export type PreferenciaDeTema = 'claro' | 'oscuro' | 'sistema';

/** Se guarda en una cookie y no en localStorage: así también la lee el login de Keycloak (:8180). */
export const COOKIE_DE_TEMA = 'capypedidos-tema';

/**
 * Claro, oscuro o el del sistema operativo. Los colores de Material 3 ya vienen con las dos
 * versiones (light-dark()), así que cambiar de tema es solo cambiar el color-scheme del documento.
 */
@Injectable({ providedIn: 'root' })
export class Tema {
  private readonly documento = inject(DOCUMENT);
  private readonly sistemaOscuro = this.documento.defaultView?.matchMedia(
    '(prefers-color-scheme: dark)',
  );
  private readonly sistemaEsOscuro = signal(this.sistemaOscuro?.matches ?? false);
  private readonly elegida = signal<PreferenciaDeTema>(leerCookie(this.documento.cookie));

  readonly preferencia = this.elegida.asReadonly();
  readonly oscuro = computed(() =>
    this.elegida() === 'sistema' ? this.sistemaEsOscuro() : this.elegida() === 'oscuro',
  );

  constructor() {
    this.sistemaOscuro?.addEventListener('change', (cambio) =>
      this.sistemaEsOscuro.set(cambio.matches),
    );
    effect(() => {
      const preferencia = this.elegida();
      this.documento.documentElement.style.colorScheme = ESQUEMAS[preferencia];
      this.documento.cookie =
        preferencia === 'sistema'
          ? `${COOKIE_DE_TEMA}=; path=/; max-age=0; SameSite=Lax`
          : `${COOKIE_DE_TEMA}=${preferencia}; path=/; max-age=31536000; SameSite=Lax`;
    });
  }

  elegir(preferencia: PreferenciaDeTema): void {
    this.elegida.set(preferencia);
  }
}

const ESQUEMAS: Record<PreferenciaDeTema, string> = {
  claro: 'light',
  oscuro: 'dark',
  sistema: 'light dark',
};

function leerCookie(cookies: string): PreferenciaDeTema {
  const valor = cookies
    .split('; ')
    .find((c) => c.startsWith(`${COOKIE_DE_TEMA}=`))
    ?.split('=')[1];
  return valor === 'claro' || valor === 'oscuro' ? valor : 'sistema';
}
