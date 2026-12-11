import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { TimeoutError } from 'rxjs';
import { AccountSummary, CreateTransfer, TransferItem, TransferResult } from '../../domain/transferencias.models';
import { TransferenciasApiService } from '../../infrastructure/transferencias-api.service';

type TransferForm = FormGroup<{
  cuentaDestino: FormControl<string>;
  monto: FormControl<number | null>;
  descripcion: FormControl<string>;
}>;

interface RetryableRequest {
  payload: CreateTransfer;
  key: string;
}

@Component({
  selector: 'app-transfer-page',
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink],
  templateUrl: './transfer-page.html',
  styleUrl: './transfer-page.css'
})
export class TransferPage {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(TransferenciasApiService);
  private readonly destroyRef = inject(DestroyRef);
  private retryableRequest: RetryableRequest | null = null;

  readonly account = signal<AccountSummary | null>(null);
  readonly items = signal<TransferItem[]>([]);
  readonly page = signal(1);
  readonly hasMore = signal(false);
  readonly historyLoading = signal(false);
  readonly submitting = signal(false);
  readonly historyError = signal('');
  readonly formError = signal('');
  readonly successMessage = signal('');
  readonly routeError = signal('');
  readonly serverFieldErrors = signal<Record<string, string>>({});

  readonly form: TransferForm = new FormGroup({
    cuentaDestino: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\d{10}$/)]
    }),
    monto: new FormControl<number | null>(null, {
      validators: [Validators.required, Validators.min(1000), Validators.max(3000000), Validators.pattern(/^\d+$/)]
    }),
    descripcion: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(40), Validators.pattern(/^[\p{L}\p{N} .,-]*$/u)]
    })
  });

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const number = params.get('numero') ?? '';
      this.account.set(null);
      this.items.set([]);
      this.page.set(1);
      this.hasMore.set(false);
      if (!/^\d{10}$/.test(number)) {
        this.routeError.set('La cuenta de la ruta debe tener 10 dígitos.');
        return;
      }
      this.routeError.set('');
      this.loadHistory(number, 1);
    });

    this.form.controls.cuentaDestino.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.clearServerFieldError('cuentaDestino');
      this.resetPendingRequest();
    });
    this.form.controls.monto.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.clearServerFieldError('monto');
      this.resetPendingRequest();
    });
    this.form.controls.descripcion.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.clearServerFieldError('descripcion');
      this.resetPendingRequest();
    });
  }

  amount(): number {
    return this.form.controls.monto.value ?? 0;
  }

  estimatedGmf(): number {
    if (this.account()?.exentaGmf) return 0;
    return Math.floor((this.amount() * 4 + 500) / 1000);
  }

  estimatedTotal(): number {
    return this.amount() + this.estimatedGmf();
  }

  fieldInvalid(name: keyof TransferForm['controls']): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty) || Boolean(this.serverFieldErrors()[name]);
  }

  fieldError(name: keyof TransferForm['controls']): string {
    const serverMessage = this.serverFieldErrors()[name];
    if (serverMessage) return serverMessage;

    const errors: ValidationErrors | null = this.form.controls[name].errors;
    if (!errors) return '';
    if (errors['required']) return 'Este campo es obligatorio.';
    if (errors['min']) return 'El monto mínimo es $1.000.';
    if (errors['max']) return 'El monto máximo es $3.000.000.';
    if (errors['maxlength']) return 'La descripción admite hasta 40 caracteres.';
    if (errors['pattern'] && name === 'cuentaDestino') return 'Ingresa una cuenta de destino de 10 dígitos.';
    if (errors['pattern'] && name === 'monto') return 'El monto debe ser un número entero de pesos.';
    if (errors['pattern']) return 'Usa solo letras, números, espacios y los signos . , -.';
    return 'Revisa este campo.';
  }

  submit(): void {
    this.form.markAllAsTouched();
    this.formError.set('');
    this.successMessage.set('');
    if (this.form.invalid || !this.account()) return;

    const payload: CreateTransfer = {
      cuentaOrigen: this.account()!.numero,
      cuentaDestino: this.form.controls.cuentaDestino.value,
      monto: this.form.controls.monto.value!,
      descripcion: this.form.controls.descripcion.value.trim() || null
    };
    const sameAsPending = this.retryableRequest
      && JSON.stringify(this.retryableRequest.payload) === JSON.stringify(payload);
    const request = sameAsPending ? this.retryableRequest! : { payload, key: crypto.randomUUID() };
    this.retryableRequest = request;
    this.submitting.set(true);

    this.api.createTransfer(request.payload, request.key).subscribe({
      next: (result) => this.onTransferSuccess(result),
      error: (error: unknown) => this.onTransferError(error),
      complete: () => this.submitting.set(false)
    });
  }

  previousPage(): void {
    if (this.page() > 1 && this.account()) this.loadHistory(this.account()!.numero, this.page() - 1);
  }

  nextPage(): void {
    if (this.hasMore() && this.account()) this.loadHistory(this.account()!.numero, this.page() + 1);
  }

  formatDate(date: string): string {
    return new Intl.DateTimeFormat('es-CO', {
      dateStyle: 'medium',
      timeStyle: 'short',
      timeZone: 'America/Bogota'
    }).format(new Date(date));
  }

  private loadHistory(number: string, page: number): void {
    this.historyLoading.set(true);
    this.historyError.set('');
    this.api.getHistory(number, page).subscribe({
      next: (history) => {
        this.account.set(history.cuenta);
        this.items.set(history.items);
        this.page.set(history.pagina);
        this.hasMore.set(history.hayMas);
      },
      error: (error: unknown) => {
        this.historyError.set(this.messageFor(error, 'No fue posible cargar el historial. Intenta nuevamente.'));
        this.historyLoading.set(false);
      },
      complete: () => this.historyLoading.set(false)
    });
  }

  private onTransferSuccess(result: TransferResult): void {
    this.submitting.set(false);
    this.retryableRequest = null;
    this.form.reset({ cuentaDestino: '', monto: null, descripcion: '' });
    this.serverFieldErrors.set({});
    this.formError.set('');
    this.successMessage.set(
      `Transferencia aplicada. Comprobante ${result.id}; total debitado ${this.formatMoney(result.totalDebitado)}.`
    );
    if (this.account()) this.loadHistory(this.account()!.numero, 1);
  }

  private onTransferError(error: unknown): void {
    this.submitting.set(false);
    const fields = this.serverFields(error);
    this.serverFieldErrors.set(fields);
    if (Object.keys(fields).length) {
      this.formError.set('Revisa los datos indicados antes de continuar.');
      this.retryableRequest = null;
      return;
    }

    if (error instanceof TimeoutError) {
      this.formError.set('La solicitud tardó más de 5 segundos. No la enviamos de nuevo automáticamente. Puedes reintentar sin riesgo de duplicarla.');
    } else {
      this.formError.set(this.messageFor(error, 'No fue posible completar la transferencia. Puedes reintentar la misma solicitud.'));
    }
  }

  private serverFields(error: unknown): Record<string, string> {
    if (!(error instanceof HttpErrorResponse)) return {};
    const body = error.error as { campos?: Array<{ campo?: string; mensaje?: string }> } | null;
    if (!Array.isArray(body?.campos)) return {};
    const fieldMap: Record<string, string> = {
      cuentaDestino: 'cuentaDestino',
      monto: 'monto',
      descripcion: 'descripcion',
      'Idempotency-Key': ''
    };
    return body.campos.reduce<Record<string, string>>((result, field) => {
      const control = field.campo ? fieldMap[field.campo] : undefined;
      if (control && field.mensaje) result[control] = field.mensaje;
      return result;
    }, {});
  }

  private messageFor(error: unknown, fallback: string): string {
    if (error instanceof TimeoutError) {
      return 'El servicio tardó más de 5 segundos. Verifica tu conexión y vuelve a intentar.';
    }
    if (error instanceof HttpErrorResponse) {
      const body = error.error as { codigo?: string; mensaje?: string } | null;
      if (body?.codigo === 'SESION_EXPIRADA') return 'Tu sesión expiró. Intenta nuevamente para iniciar una sesión nueva.';
      if (body?.mensaje) return body.mensaje;
    }
    return fallback;
  }

  private formatMoney(value: number): string {
    return new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 }).format(value);
  }

  private clearServerFieldError(name: string): void {
    if (this.serverFieldErrors()[name]) {
      const next = { ...this.serverFieldErrors() };
      delete next[name];
      this.serverFieldErrors.set(next);
      this.formError.set('');
    }
  }

  private resetPendingRequest(): void {
    this.retryableRequest = null;
  }
}

