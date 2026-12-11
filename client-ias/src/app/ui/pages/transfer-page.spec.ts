import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import * as axe from 'axe-core';
import { TransferPage } from './transfer-page';

describe('Transferencias', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TransferPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { paramMap: of(convertToParamMap({ numero: '0012340190' })) }
        }
      ]
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function createComponent() {
    const fixture = TestBed.createComponent(TransferPage);
    fixture.detectChanges();
    const history = http.expectOne((request) =>
      request.url === '/api/v1/cuentas/0012340190/transferencias'
      && request.params.get('pagina') === '1'
      && request.params.get('tamano') === '20'
    );
    history.flush({
      cuenta: {
        numero: '0012340190',
        saldoDisponible: 500000,
        exentaGmf: false,
        topeDisponibleHoy: 3000000
      },
      items: [],
      pagina: 1,
      tamano: 20,
      hayMas: false
    });
    fixture.detectChanges();
    return fixture;
  }

  it('muestra la pantalla y los campos accesibles de transferencia', () => {
    const fixture = createComponent();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('h1')?.textContent).toContain('Transferencias');
    expect(element.querySelector('label[for="destination"]')?.textContent).toContain('Cuenta destino');
    expect(element.querySelector('label[for="amount"]')?.textContent).toContain('Monto a transferir');
    expect(element.querySelector('table caption')?.textContent).toContain('Historial de transferencias');
  });

  it('pasa la revisión automática axe de criterios WCAG 2.2 AA', async () => {
    const fixture = createComponent();
    const results = await axe.run(fixture.nativeElement, {
      runOnly: {
        type: 'tag',
        values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']
      }
    });

    expect(results.violations.map((violation) => violation.id)).toEqual([]);
  });

  it('valida campos requeridos y monto antes de enviar', () => {
    const fixture = createComponent();
    const component = fixture.componentInstance;

    component.form.controls.cuentaDestino.setValue('123');
    component.form.controls.monto.setValue(999);
    component.submit();
    fixture.detectChanges();

    expect(component.form.controls.cuentaDestino.invalid).toBe(true);
    expect(component.form.controls.monto.invalid).toBe(true);
    expect(component.fieldError('cuentaDestino')).toContain('10 dígitos');
    expect(component.fieldError('monto')).toContain('$1.000');
    http.expectNone((request) => request.method === 'POST');
  });

  it('envía con clave de idempotencia, muestra el comprobante y actualiza historial', () => {
    const fixture = createComponent();
    const component = fixture.componentInstance;
    component.form.setValue({
      cuentaDestino: '0098762290',
      monto: 150000,
      descripcion: 'Pago cuota'
    });

    component.submit();
    const transfer = http.expectOne('/api/v1/transferencias');
    expect(transfer.request.method).toBe('POST');
    expect(transfer.request.headers.get('Idempotency-Key')).toBeTruthy();
    expect(transfer.request.body).toEqual({
      cuentaOrigen: '0012340190',
      cuentaDestino: '0098762290',
      monto: 150000,
      descripcion: 'Pago cuota'
    });
    transfer.flush({
      id: 'T-10',
      estado: 'APLICADA',
      monto: 150000,
      gmf: 600,
      totalDebitado: 150600,
      fechaHora: '2026-11-19T15:02:11Z',
      saldoDisponible: 349400
    }, { status: 201, statusText: 'Created' });
    const refreshedHistory = http.expectOne((request) =>
      request.url === '/api/v1/cuentas/0012340190/transferencias'
      && request.params.get('pagina') === '1'
    );
    refreshedHistory.flush({
      cuenta: {
        numero: '0012340190',
        saldoDisponible: 349400,
        exentaGmf: false,
        topeDisponibleHoy: 2850000
      },
      items: [],
      pagina: 1,
      tamano: 20,
      hayMas: false
    });
    fixture.detectChanges();

    expect(component.successMessage()).toContain('T-10');
    expect(component.form.controls.cuentaDestino.value).toBe('');
  });

  it('reutiliza la clave al reintentar una respuesta incierta y no reenvía automáticamente', () => {
    const fixture = createComponent();
    const component = fixture.componentInstance;
    component.form.setValue({
      cuentaDestino: '0098762290',
      monto: 150000,
      descripcion: 'Pago cuota'
    });

    component.submit();
    const firstAttempt = http.expectOne('/api/v1/transferencias');
    const idempotencyKey = firstAttempt.request.headers.get('Idempotency-Key');
    firstAttempt.error(new ProgressEvent('error'));
    http.expectNone('/api/v1/transferencias');

    component.submit();
    const retry = http.expectOne('/api/v1/transferencias');
    expect(retry.request.headers.get('Idempotency-Key')).toBe(idempotencyKey);
    retry.flush({
      id: 'T-11',
      estado: 'APLICADA',
      monto: 150000,
      gmf: 600,
      totalDebitado: 150600,
      fechaHora: '2026-11-19T15:02:11Z',
      saldoDisponible: 349400
    }, { status: 201, statusText: 'Created' });
    http.expectOne((request) => request.url === '/api/v1/cuentas/0012340190/transferencias')
      .flush({
        cuenta: {
          numero: '0012340190',
          saldoDisponible: 349400,
          exentaGmf: false,
          topeDisponibleHoy: 2850000
        },
        items: [],
        pagina: 1,
        tamano: 20,
        hayMas: false
      });
  });
});
