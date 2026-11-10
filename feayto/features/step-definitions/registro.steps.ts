import { Given, When, Then } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld } from '../support/world';
import { FEAYTO_URL } from '../data/credenciales';

Given(
  'que el usuario está en la página de registro',
  async function (this: CustomWorld) {
    // Contamos las llamadas al backend de registro para comprobar que no se envían
    this.page.on('request', peticion => {
      if (peticion.url().includes('/registerMunicipio')) {
        this.peticionesRegistro++;
      }
    });
    await this.page.goto(`${FEAYTO_URL}/registro`);
  }
);

When(
  'introduce el nombre {string}, los apellidos {string} y el email {string}',
  async function (this: CustomWorld, nombre: string, apellidos: string, email: string) {
    await this.page.locator('[formControlName="nombre"]').fill(nombre);
    await this.page.locator('[formControlName="apellidos"]').fill(apellidos);
    await this.page.locator('[formControlName="email"]').fill(email);
  }
);

When(
  'introduce el municipio {string}',
  async function (this: CustomWorld, municipio: string) {
    await this.page.locator('[formControlName="municipio"]').fill(municipio);
  }
);

When(
  'introduce la contraseña {string} y la confirmación {string}',
  async function (this: CustomWorld, pwd1: string, pwd2: string) {
    await this.page.locator('[formControlName="pwd1"]').fill(pwd1);
    await this.page.locator('[formControlName="pwd2"]').fill(pwd2);
  }
);

When(
  'pulsa el botón de registrarse',
  async function (this: CustomWorld) {
    // Si el formulario no es válido el botón está deshabilitado y no se puede pulsar
    const boton = this.page.locator('app-registro button[type="submit"]');
    if (await boton.isEnabled()) {
      await boton.click();
    }
  }
);

Then(
  'se valida el formulario de registro',
  async function (this: CustomWorld) {
    // Tras pulsar el botón, el usuario sigue en la página de registro
    assert.ok(new URL(this.page.url()).pathname.endsWith('/registro'));
  }
);
