import { DOCUMENT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { COOKIE_DE_TEMA, Tema } from './tema';

function documentoDePrueba(cookie = '', sistemaOscuro = false) {
  const oyentes: ((cambio: { matches: boolean }) => void)[] = [];
  const documento = {
    cookie,
    documentElement: { style: { colorScheme: '' } },
    defaultView: {
      matchMedia: () => ({
        matches: sistemaOscuro,
        addEventListener: (_: string, oyente: (cambio: { matches: boolean }) => void) =>
          oyentes.push(oyente),
      }),
    },
  };
  const cambiarSistema = (oscuro: boolean) => oyentes.forEach((o) => o({ matches: oscuro }));
  return { documento, cambiarSistema };
}

function crear(documento: object) {
  TestBed.configureTestingModule({ providers: [{ provide: DOCUMENT, useValue: documento }] });
  const tema = TestBed.inject(Tema);
  TestBed.tick();
  return tema;
}

describe('Tema', () => {
  it('sin elección, sigue al sistema operativo', () => {
    const { documento, cambiarSistema } = documentoDePrueba('', false);
    const tema = crear(documento);

    expect(tema.preferencia()).toBe('sistema');
    expect(documento.documentElement.style.colorScheme).toBe('light dark');
    expect(tema.oscuro()).toBe(false);

    cambiarSistema(true);
    expect(tema.oscuro()).toBe(true);
  });

  it('elegir oscuro cambia el esquema y lo guarda en la cookie', () => {
    const { documento } = documentoDePrueba();
    const tema = crear(documento);

    tema.elegir('oscuro');
    TestBed.tick();

    expect(tema.oscuro()).toBe(true);
    expect(documento.documentElement.style.colorScheme).toBe('dark');
    expect(documento.cookie).toContain(`${COOKIE_DE_TEMA}=oscuro`);
  });

  it('recuerda lo elegido en una visita anterior', () => {
    const { documento } = documentoDePrueba(`otra=1; ${COOKIE_DE_TEMA}=claro`, true);
    const tema = crear(documento);

    expect(tema.preferencia()).toBe('claro');
    expect(tema.oscuro()).toBe(false);
    expect(documento.documentElement.style.colorScheme).toBe('light');
  });

  it('volver al sistema borra la cookie', () => {
    const { documento } = documentoDePrueba(`${COOKIE_DE_TEMA}=oscuro`);
    const tema = crear(documento);

    tema.elegir('sistema');
    TestBed.tick();

    expect(documento.cookie).toContain('max-age=0');
  });

  it('ignora un valor desconocido en la cookie', () => {
    const { documento } = documentoDePrueba(`${COOKIE_DE_TEMA}=violeta`);

    expect(crear(documento).preferencia()).toBe('sistema');
  });
});
