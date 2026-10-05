import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { UsurioService } from './usurio.service';

describe('UsurioService', () => {
  let service: UsurioService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(UsurioService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
