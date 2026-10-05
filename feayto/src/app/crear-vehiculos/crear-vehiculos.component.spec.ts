import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { CrearVehiculosComponent } from './crear-vehiculos.component';

describe('CrearVehiculosComponent', () => {
  let component: CrearVehiculosComponent;
  let fixture: ComponentFixture<CrearVehiculosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CrearVehiculosComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(CrearVehiculosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
