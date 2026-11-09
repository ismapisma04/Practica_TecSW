import { When, Then } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld } from '../support/world';

async function contarVehiculos(world: CustomWorld): Promise<number> {
  return world.page.locator('app-crear-vehiculos tbody tr').count();
}

Then(
  'se muestra la pantalla de creación de vehículos',
  async function (this: CustomWorld) {
    await this.page
      .getByRole('heading', { level: 1, name: 'Creación de vehículos' })
      .waitFor({ state: 'visible' });
  }
);

When(
  'crea {int} vehículos',
  async function (this: CustomWorld, numero: number) {
    // Esperamos a que la lista inicial (GET /getVehiculos) haya llegado
    await this.page.waitForLoadState('networkidle');
    this.numeroVehiculosInicial = await contarVehiculos(this);

    await this.page.locator('app-crear-vehiculos input[type="number"]').fill(String(numero));

    const respuesta = this.page.waitForResponse(r => r.url().includes('/vehiculos/createVehicles'));
    await this.page.getByRole('button', { name: 'Crear vehículos' }).last().click();
    await respuesta;
    await this.page.waitForLoadState('networkidle');
  }
);

Then(
  'la lista de vehículos tiene {int} vehículos más',
  async function (this: CustomWorld, numero: number) {
    const esperado = this.numeroVehiculosInicial + numero;
    await this.page.waitForFunction(
      n => document.querySelectorAll('app-crear-vehiculos tbody tr').length === n,
      esperado
    );
    assert.equal(await contarVehiculos(this), esperado);
  }
);

Then(
  'se informa de que se admiten como máximo {int} vehículos',
  async function (this: CustomWorld, maximo: number) {
    // El alert() se gestiona de forma asíncrona en world.ts: esperamos a que llegue
    for (let i = 0; i < 50 && !this.ultimoDialogo; i++) {
      await new Promise(resolve => setTimeout(resolve, 100));
    }
    assert.ok(this.ultimoDialogo, 'No se ha mostrado ningún mensaje');
    assert.match(this.ultimoDialogo!, new RegExp(`${maximo}`));
  }
);
