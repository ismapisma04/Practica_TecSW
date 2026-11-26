import { Given, Then, When } from '@cucumber/cucumber';
import assert from 'node:assert/strict';
import { expect } from 'playwright/test';
import { CustomWorld } from '../support/world';
import { FEUS_URL } from '../support/config';
import {
  alquilerActual, bicisDisponibles, bicisEnSimulador,
  crearCiudadanoConCuota, prepararDestinoConHueco, prepararEstacionOrigen
} from '../support/api';

// =================================================================== Antecedentes

Given('una estación de recarga con bicicletas activas disponibles y una bicicleta no activa',
  async function (this: CustomWorld) {
    const { origen, matriculaNoActiva } = await prepararEstacionOrigen();
    this.origen = origen;
    this.matriculaNoActiva = matriculaNoActiva;
  });

Given('otra estación del mismo municipio con hueco libre', async function (this: CustomWorld) {
  await prepararDestinoConHueco(this.origen.id);
});

Given('un ciudadano registrado, con la cuenta confirmada y la cuota de 100 € pagada',
  async function (this: CustomWorld) {
    this.ciudadano = await crearCiudadanoConCuota();
  });

Given('que el ciudadano no tiene ninguna bicicleta sin devolver', async function (this: CustomWorld) {
  // RN-ALQ-02: comprobado antes de empezar, así un fallo aquí no se confunde con uno del caso de uso
  const actual = await alquilerActual(this.ciudadano.token);
  assert.ok(!actual || actual.estado !== 'EN_CURSO', 'El ciudadano de prueba ya tiene una bici sin devolver');
});

// =================================================================== Paso 1: login

Given('que el ciudadano ha iniciado sesión en feus', async function (this: CustomWorld) {
  await this.page.goto(`${FEUS_URL}/login`);
  await this.page.locator('[formControlName="email"]').fill(this.ciudadano.email);
  await this.page.locator('[formControlName="pwd"]').fill(this.ciudadano.pwd);
  await this.page.locator('button[type="submit"]').click();
  await this.page.waitForURL('**/alquilar');
  await expect(this.page.getByRole('heading', { name: 'Alquila una bicicleta' })).toBeVisible();
});

// =================================================================== Paso 2: ubicación

When('el navegador obtiene su ubicación junto a la estación de recarga', async function (this: CustomWorld) {
  // La posición que devolverá navigator.geolocation (RT-LOC-03): la de la estación de origen
  await this.context.setGeolocation({ latitude: this.origen.latitud, longitude: this.origen.longitud });
  await this.page.getByRole('button', { name: 'Usar mi ubicación' }).click();
  await expect(this.page.getByText('Tu ubicación:')).toBeVisible();
});

Then('se le muestra esa estación como la estación en la que se encuentra', async function (this: CustomWorld) {
  const seleccionada = this.page.locator('.st-card.active');
  await expect(seleccionada).toContainText(this.origen.nombre);
  await expect(seleccionada.locator('.near')).toHaveText('La más cercana');
});

// =================================================================== Paso 3: bicis disponibles

Then('se muestran las bicicletas disponibles en la estación con su porcentaje de batería',
  async function (this: CustomWorld) {
    const tarjetas = this.page.locator('.bike-card');
    await expect(tarjetas.first()).toBeVisible();

    // Cada bici enseña su batería en %
    for (const tarjeta of await tarjetas.all())
      await expect(tarjeta.locator('.battery small')).toHaveText(/^\d{1,3}%$/);

    // Lo mostrado coincide con lo que bealquileres dice que está disponible (RN-ALQ-01)
    const enPantalla = (await this.page.locator('.bike-card .plate').allTextContents()).map(s => s.trim()).sort();
    const segunBackend = (await bicisDisponibles(await this.tokenCiudadano(), this.origen.id)).map(v => v.matricula).sort();
    assert.deepEqual(enPantalla, segunBackend);
    assert.ok(enPantalla.length >= 2, 'Deberían ofrecerse al menos las 2 bicis preparadas');
  });

Then('no se ofrece la bicicleta no activa', async function (this: CustomWorld) {
  // RN-BIC-04: la bici marcada como no activa está aparcada en la estación pero no se ofrece
  await expect(this.page.locator('.bike-card .plate', { hasText: this.matriculaNoActiva })).toHaveCount(0);
});

// =================================================================== Pasos 4 a 6: elegir y alquilar

When('elige una bicicleta y una estación de destino', async function (this: CustomWorld) {
  const bici = this.page.locator('.bike-card').first();
  this.matriculaElegida = (await bici.locator('.plate').textContent())!.trim();
  await bici.click();
  await expect(bici).toHaveClass(/active/);

  const destino = this.page.getByRole('listbox', { name: 'Estación de destino' }).getByRole('option').first();
  this.destinoElegido = (await destino.locator('span').first().textContent())!.trim();
  await destino.click();
  await expect(destino).toHaveClass(/active/);
});

When('pulsa el botón de alquilar', async function (this: CustomWorld) {
  await this.page.getByRole('button', { name: `Alquilar ${this.matriculaElegida}` }).click();
});

// =================================================================== Paso 7 y 8: oráculos

Then('feus le informa de que puede utilizar la bicicleta', async function (this: CustomWorld) {
  await expect(this.page.locator('.msg.ok')).toHaveText(`¡Listo! Ya puedes usar la bicicleta ${this.matriculaElegida}.`);
  await expect(this.page.locator('.msg.err')).toHaveCount(0);
});

Then('bealquileres registra el alquiler de esa bicicleta a nombre del ciudadano', async function (this: CustomWorld) {
  // Se consulta con el token del ciudadano: el alquiler es SUYO
  const alquiler = await alquilerActual(await this.tokenCiudadano());
  assert.ok(alquiler, 'bealquileres no tiene ningún alquiler del ciudadano');
  assert.equal(alquiler.matricula, this.matriculaElegida);
  assert.equal(alquiler.origen, this.origen.nombre);
  assert.equal(alquiler.destino, this.destinoElegido);
  // Con el simulador muy acelerado la bici podría haber llegado ya (Dejar)
  assert.ok(['EN_CURSO', 'DEVUELTO'].includes(alquiler.estado), `Estado inesperado: ${alquiler.estado}`);
});

Then('la bicicleta deja de estar disponible en la estación de origen', async function (this: CustomWorld) {
  const disponibles = await bicisDisponibles(await this.tokenCiudadano(), this.origen.id);
  assert.ok(!disponibles.some(v => v.matricula === this.matriculaElegida),
    'La bici alquilada se sigue ofreciendo en la estación de origen (RC-CON-01)');
});

Then('el simulador ha iniciado la ruta de la bicicleta', async function (this: CustomWorld) {
  const token = await this.tokenCiudadano();
  const alquiler = (await alquilerActual(token))!;
  // La bici aparece circulando en el simulador con este alquiler, o ya la ha devuelto él (Dejar)
  const limite = Date.now() + 10_000;
  for (;;) {
    const circulando = (await bicisEnSimulador(this.origen.municipio)).some(v => v.alquilerId === alquiler.id);
    const devuelta = (await alquilerActual(token))?.estado === 'DEVUELTO';
    if (circulando || devuelta) return;
    if (Date.now() > limite) assert.fail(`El simulador no está moviendo la bici del alquiler ${alquiler.id}`);
    await new Promise(r => setTimeout(r, 500));
  }
});
