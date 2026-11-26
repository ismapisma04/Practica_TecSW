import { setDefaultTimeout } from '@cucumber/cucumber';

// La preparación de datos (registro, compra de bicis...) y slowMo superan los 5 s por defecto
setDefaultTimeout(120_000);

export const FEUS_URL = process.env['FEUS_URL'] ?? 'http://localhost:4201';
export const BEUSU_URL = process.env['BEUSU_URL'] ?? 'http://localhost:8080';
export const BEALQUILERES_URL = process.env['BEALQUILERES_URL'] ?? 'http://localhost:8081';
export const SIMULADOR_URL = process.env['SIMULADOR_URL'] ?? 'http://localhost:8082';

/** Municipio de las pruebas y empleado que prepara sus estaciones y bicicletas */
export const MUNICIPIO = process.env['E2E_MUNICIPIO'] ?? 'Almagro';
export const CENTRO_MUNICIPIO = { lat: 38.8887, lon: -3.7119 };
export const EMPLEADO_EMAIL = process.env['E2E_EMPLEADO'] ?? 'e2e.empleado@uclm.es';
export const PWD = process.env['E2E_PWD'] ?? 'E2e12345';
