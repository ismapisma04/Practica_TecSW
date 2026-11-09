import { credenciales, FEAYTO_URL } from '../data/credenciales';
import { CustomWorld } from '../support/world';

/**
 * Login completo reutilizable como precondición de otros escenarios: no "simula"
 * la autenticación, ejecuta de verdad la interfaz de login y espera a /menu.
 */
export async function inicioDeSesionCorrecto(world: CustomWorld) {
  const credencial = credenciales.find(c => c.valida);
  if (!credencial) {
    throw new Error('No hay credenciales válidas configuradas');
  }

  await world.page.goto(`${FEAYTO_URL}/login`);

  await world.page
    .locator('[formControlName="email"]')
    .fill(credencial.email);

  await world.page
    .locator('[formControlName="pwd"]')
    .fill(credencial.pwd);

  await world.page
    .locator('button[type="submit"]')
    .click();

  await world.page.waitForURL('**/menu');
}
