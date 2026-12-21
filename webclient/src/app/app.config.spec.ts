import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { VersionService } from '../generated/api';
import { appConfig } from './app.config';
import { RuntimeConfig } from './runtime-config';

describe('appConfig', () => {
  function versionRequestUrl(runtimeConfig: RuntimeConfig): string {
    TestBed.configureTestingModule({
      providers: [...appConfig(runtimeConfig).providers, provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);

    TestBed.inject(VersionService).getVersion().subscribe();

    const request = http.expectOne(() => true);
    http.verify();
    return request.request.url;
  }

  it('lets the API client call the configured server', () => {
    expect(versionRequestUrl({ serverUrl: 'https://chat.example.org' })).toBe(
      'https://chat.example.org/api/v1/version',
    );
  });

  it('lets the API client call its own address without a configured server', () => {
    expect(versionRequestUrl({})).toBe('/api/v1/version');
  });
});
