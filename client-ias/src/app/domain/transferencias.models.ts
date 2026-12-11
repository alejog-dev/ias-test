export interface AccountSummary {
  numero: string;
  saldoDisponible: number;
  exentaGmf: boolean;
  topeDisponibleHoy: number;
}

export interface TransferItem {
  id: string;
  fechaHora: string;
  sentido: 'ENVIADA' | 'RECIBIDA';
  contraparte: string;
  monto: number;
  gmf: number;
  descripcion: string | null;
}

export interface AccountHistory {
  cuenta: AccountSummary;
  items: TransferItem[];
  pagina: number;
  tamano: number;
  hayMas: boolean;
}

export interface CreateTransfer {
  cuentaOrigen: string;
  cuentaDestino: string;
  monto: number;
  descripcion: string | null;
}

export interface TransferResult {
  id: string;
  estado: string;
  monto: number;
  gmf: number;
  totalDebitado: number;
  fechaHora: string;
  saldoDisponible: number;
}
