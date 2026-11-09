import { setDefaultTimeout } from '@cucumber/cucumber';

// slowMo ralentiza las acciones; con el valor por defecto de Cucumber (5 s) algunos pasos fallarían
setDefaultTimeout(30_000);
