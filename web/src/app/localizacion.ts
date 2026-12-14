import { registerLocaleData } from '@angular/common';
import localeEsAr from '@angular/common/locales/es-AR';
import { DEFAULT_CURRENCY_CODE, LOCALE_ID, Provider } from '@angular/core';

registerLocaleData(localeEsAr);

/** Precios en pesos y fechas en castellano, como se escriben en Argentina: $ 4.500,50. */
export function provideEspanolDeArgentina(): Provider[] {
  return [
    { provide: LOCALE_ID, useValue: 'es-AR' },
    { provide: DEFAULT_CURRENCY_CODE, useValue: 'ARS' },
  ];
}
