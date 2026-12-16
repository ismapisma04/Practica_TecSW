import { After, Before, IWorldOptions, setWorldConstructor, World } from '@cucumber/cucumber';
import { Browser, BrowserContext, chromium, Page } from 'playwright';
import { FEUS_URL } from './config';
import { Estacion } from './api';

/**
 * Contexto ("World") de cada escenario: navegador, contexto y página propios, para que
 * los escenarios queden aislados, y los datos que unos pasos dejan a otros.
 */
export class CustomWorld extends World {
  browser!: Browser;
  context!: BrowserContext;
  page!: Page;

  // --- Datos preparados en los Antecedentes
  origen!: Estacion;
  matriculaNoActiva!: string;
  /** token: sesión abierta por la API al prepararlo (la del escenario la abre el login por la UI) */
  ciudadano!: { email: string; pwd: string; token: string; secreto2FA?: string };
  /** Bici a la que el escenario le ha bajado la batería (RN-ALQ-04) */
  biciPocaBateria?: { id: number; matricula: string };
  /** Acciones para dejar los datos como estaban al acabar el escenario (reejecutable, 12.1) */
  limpiezas: (() => Promise<void>)[] = [];

  // --- Datos que se eligen durante el escenario
  matriculaElegida = '';
  destinoElegido = '';

  constructor(options: IWorldOptions) {
    super(options);
  }

  /** Token de sesión que feus guardó en su cookie tras el login */
  async tokenCiudadano(): Promise<string> {
    const cookie = (await this.context.cookies(FEUS_URL)).find(c => c.name === 'feusSessionToken');
    if (!cookie) throw new Error('feus no ha guardado el token de sesión');
    return decodeURIComponent(cookie.value);
  }
}

setWorldConstructor(CustomWorld);

Before(async function (this: CustomWorld) {
  // HEADLESS=true para ejecutarlo sin ver el navegador
  const headless = process.env['HEADLESS'] === 'true';
  this.browser = await chromium.launch({
    headless,
    slowMo: headless ? 0 : Number(process.env['SLOWMO'] ?? 300)
  });
  // Permiso de geolocalización concedido: el paso "obtiene su ubicación" fija la posición
  // y feus usa de verdad navigator.geolocation (RT-LOC-03)
  this.context = await this.browser.newContext({ permissions: ['geolocation'] });
  this.page = await this.context.newPage();
});

After(async function (this: CustomWorld) {
  for (const limpiar of this.limpiezas.reverse()) {
    try { await limpiar(); } catch (e) { console.warn('Limpieza fallida:', (e as Error).message); }
  }
  await this.context?.close();
  await this.browser?.close();
});
