import { Given, When, Then } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld } from '../support/world';
import { FEAYTO_URL } from '../data/credenciales';
import { inicioDeSesionCorrecto } from './inicioDeSesionCorrecto.steps';

Given(
  'que el usuario ha iniciado sesión correctamente',
  async function (this: CustomWorld) {
    await inicioDeSesionCorrecto(this);
  }
);

Given(
  'que el usuario no ha iniciado sesión',
  async function (this: CustomWorld) {
    // Contexto de navegador nuevo: sin cookies, luego sin token
    const cookies = await this.context.cookies();
    assert.equal(cookies.find(c => c.name === 'sessionToken'), undefined);
  }
);

When(
  'pulsa el botón {string}',
  async function (this: CustomWorld, nombreBoton: string) {
    await this.page
      .getByRole('button', { name: nombreBoton })
      .click();
  }
);

When(
  'navega directamente a {string}',
  async function (this: CustomWorld, ruta: string) {
    await this.page.goto(`${FEAYTO_URL}${ruta}`);
  }
);

Then(
  'permanece en la página de inicio de sesión',
  async function (this: CustomWorld) {
    await this.page.waitForURL('**/login**');
    assert.ok(new URL(this.page.url()).pathname.endsWith('/login'));
  }
);

Then(
  'se muestra el menú principal',
  async function (this: CustomWorld) {
    await this.page.waitForURL('**/menu');
    await this.page
      .getByRole('heading', { level: 1, name: 'Opciones' })
      .waitFor({ state: 'visible' });
  }
);
