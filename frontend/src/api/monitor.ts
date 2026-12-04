// Monitor (docs/02 §1 Lain-lain, §2/§3 outbox): audit trail, integration log, event FAH gabungan.
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { klaim, originasi, sertifikat } from './client';
import type { AuditTrail, IntegrationLog, OutboxEvent } from './types';

const tanpaKosong = (o: Record<string, unknown>) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined && v !== ''));

export interface FilterAudit {
  entitas?: string;
  aksi?: string;
  user?: string;
  page: number;
  size: number;
}

export const useAudit = (f: FilterAudit) =>
  useQuery({
    queryKey: ['audit', f],
    queryFn: () => originasi.halaman<AuditTrail>('/audit', tanpaKosong({ ...f })),
    placeholderData: keepPreviousData,
    refetchInterval: 5000,
  });

export interface FilterLog {
  kode?: string;
  sukses?: boolean;
  page: number;
  limit: number;
}

export const useIntegrationLog = (f: FilterLog) =>
  useQuery({
    queryKey: ['integration-log', f],
    queryFn: () => originasi.halaman<IntegrationLog>('/integration-log', tanpaKosong({ ...f })),
    placeholderData: keepPreviousData,
    refetchInterval: 5000,
  });

export type SumberEvent = 'sertifikat-ijk' | 'klaim';

/** Gabungan /api/outbox sertifikat-ijk dan klaim; satu sumber gagal tidak menggagalkan yang lain. */
export const useEventFah = () =>
  useQuery({
    queryKey: ['outbox'],
    queryFn: async () => {
      const sumber: [SumberEvent, Promise<OutboxEvent[]>][] = [
        ['sertifikat-ijk', sertifikat.get<OutboxEvent[]>('/outbox')],
        ['klaim', klaim.get<OutboxEvent[]>('/outbox')],
      ];
      const hasil = await Promise.allSettled(sumber.map(([, p]) => p));
      const status = Object.fromEntries(sumber.map(([n], i) => [n, hasil[i].status === 'fulfilled'])) as Record<SumberEvent, boolean>;
      const events = hasil
        .flatMap((r) => (r.status === 'fulfilled' && Array.isArray(r.value) ? r.value : []))
        .sort((a, b) => Date.parse(b.occurredAt) - Date.parse(a.occurredAt));
      if (hasil.every((r) => r.status === 'rejected')) throw (hasil[0] as PromiseRejectedResult).reason;
      return { events, status };
    },
    refetchInterval: 5000,
  });

/**
 * URL Kafka Console: dev = VITE_KAFKA_CONSOLE_URL; cluster = origin portal dengan awalan host "portal-" diganti
 * "kafka-console-" (Route di project yang sama). null bila tidak bisa ditentukan.
 */
export function urlKafkaConsole(): string | null {
  const env = import.meta.env.VITE_KAFKA_CONSOLE_URL as string | undefined;
  if (env) return env;
  const { protocol, host } = window.location;
  return host.startsWith('portal-') ? `${protocol}//${host.replace(/^portal-/, 'kafka-console-')}` : null;
}
