/**
 * Datos de prueba. Deben ser de una cuenta creada SOLO para pruebas y ya
 * confirmada en beusu. Para no subir contraseñas al repositorio se leen de
 * variables de entorno (buena práctica 7 de los apuntes):
 *
 *   E2E_EMAIL=pruebas@uclm.es E2E_PWD='Pruebas123' npm run e2e:cucumber
 */
export interface Credencial {
  email: string;
  pwd: string;
  valida: boolean;
}

const email = process.env['E2E_EMAIL'] ?? 'pruebas@uclm.es';
const pwd = process.env['E2E_PWD'] ?? 'Pruebas123';

export const credenciales: Credencial[] = [
  { email, pwd, valida: true },                    // Válidas
  { email, pwd: pwd + 'X', valida: false },        // Contraseña incorrecta
];

export const FEAYTO_URL = process.env['FEAYTO_URL'] ?? 'http://localhost:4200';

export const BEUSU_URL = process.env['BEUSU_URL'] ?? 'http://localhost:8080';
