import { Given, When, Then } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { CustomWorld } from '../support/world';
import { credenciales, FEAYTO_URL } from '../data/credenciales';

Given(
  'que el usuario está en la página de inicio de sesión',
  async function (this: CustomWorld) {
    await this.page.goto(`${FEAYTO_URL}/login`);
  }
);

When(
  'introduce credenciales válidas',
  async function (this: CustomWorld) {
    const credencial = credenciales.find(c => c.valida)!;
    await this.page.locator('[formControlName="email"]').fill(credencial.email);
    await this.page.locator('[formControlName="pwd"]').fill(credencial.pwd);
  }
);

When(
  'introduce credenciales incorrectas',
  async function (this: CustomWorld) {
    const credencial = credenciales.find(c => !c.valida)!;
    await this.page.locator('[formControlName="email"]').fill(credencial.email);
    await this.page.locator('[formControlName="pwd"]').fill(credencial.pwd);
  }
);

When(
  'introduce el email {string} y la contraseña {string}',
  async function (this: CustomWorld, email: string, pwd: string) {
    await this.page.locator('[formControlName="email"]').fill(email);
    await this.page.locator('[formControlName="pwd"]').fill(pwd);
  }
);

When(
  'pulsa el botón de iniciar sesión',
  async function (this: CustomWorld) {
    await this.page.locator('button[type="submit"]').click();
  }
);

Then(
  'se ha creado un token de sesión',
  async function (this: CustomWorld) {
    // El token NO se guarda en sessionStorage (véase la presentación del token
    // de sesión): vive en la cookie "sessionToken"
    const cookies = await this.context.cookies();
    const token = cookies.find(c => c.name === 'sessionToken');
    assert.ok(token?.value, 'No se ha creado la cookie sessionToken');
    const storage = await this.page.evaluate(() => sessionStorage.length);
    assert.equal(storage, 0, 'No debe usarse sessionStorage');
  }
);

Then(
  'no se crea un token de sesión',
  async function (this: CustomWorld) {
    const cookies = await this.context.cookies();
    const token = cookies.find(c => c.name === 'sessionToken');
    assert.ok(!token?.value, 'No debería existir la cookie sessionToken');
  }
);

Then(
  'se muestra un mensaje de error',
  async function (this: CustomWorld) {
    await this.page.locator('.alert-danger').waitFor({ state: 'visible' });
  }
);

Then(
  'se muestra el saludo {string}',
  async function (this: CustomWorld, saludo: string) {
    await this.page.getByText(saludo).first().waitFor({ state: 'visible' });
  }
);
