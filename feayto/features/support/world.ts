import {
  After,
  Before,
  IWorldOptions,
  setWorldConstructor,
  World
} from '@cucumber/cucumber';

import {
  Browser,
  BrowserContext,
  chromium,
  Page
} from 'playwright';

/**
 * Contexto ("World") de cada escenario: un navegador, contexto y página propios,
 * así los escenarios quedan aislados unos de otros.
 */
export class CustomWorld extends World {
  browser!: Browser;
  context!: BrowserContext;
  page!: Page;

  /** Datos que unos pasos dejan a otros dentro del MISMO escenario */
  numeroVehiculosInicial = 0;
  ultimoDialogo: string | null = null;
  peticionesRegistro = 0;

  constructor(options: IWorldOptions) {
    super(options);
  }
}

setWorldConstructor(CustomWorld);

Before(async function (this: CustomWorld) {
  // HEADLESS=true para ejecutarlo sin ver el navegador (por ejemplo, en CI)
  const headless = process.env['HEADLESS'] === 'true';
  this.browser = await chromium.launch({
    headless,
    slowMo: headless ? 0 : Number(process.env['SLOWMO'] ?? 400)
  });
  this.context = await this.browser.newContext();
  this.page = await this.context.newPage();

  // Los alert() del frontend se aceptan y se guardan para poder comprobarlos
  this.page.on('dialog', async dialog => {
    this.ultimoDialogo = dialog.message();
    await dialog.accept();
  });
});

After(async function (this: CustomWorld) {
  await this.context?.close();
  await this.browser?.close();
});
