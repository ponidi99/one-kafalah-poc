import { ExportOutlined, SyncOutlined } from '@ant-design/icons';
import { Alert, Badge, Button, Card, Descriptions, Space, Table, Tooltip, Typography } from 'antd';
import dayjs from 'dayjs';
import relativeTime from 'dayjs/plugin/relativeTime';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { urlKafkaConsole, useEventFah, type SumberEvent } from '../../api/monitor';
import type { BarisJurnal, OutboxEvent } from '../../api/types';
import FilterStatus from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { useSekarang } from '../../utils/useSekarang';
import { formatRupiah, formatWaktu, NadaTag } from '../../utils/format';

dayjs.extend(relativeTime);

const JENIS = ['PIUTANG_IJK', 'PENERIMAAN_IJK', 'UTANG_KLAIM'];
const LABEL_JENIS: Record<string, string> = { PIUTANG_IJK: 'Piutang IJK', PENERIMAAN_IJK: 'Penerimaan IJK', UTANG_KLAIM: 'Utang Klaim' };

const jenisDari = (e: OutboxEvent) => (e.data?.jenisTransaksi as string | undefined) ?? null;
const barisDari = (e: OutboxEvent) => (Array.isArray(e.data?.baris) ? (e.data.baris as BarisJurnal[]) : []);
/** Jumlah jurnal = baris debit (D dan K selalu sama); mock lama memakai data.jumlah. */
const jumlahDari = (e: OutboxEvent) => barisDari(e).find((b) => b.posisi === 'D')?.jumlah ?? (e.data?.jumlah as number | undefined) ?? null;
const referensiDari = (e: OutboxEvent) =>
  String(e.data?.referensi ?? e.data?.nomorSertifikat ?? e.data?.nomorPermohonan ?? e.data?.nomorKlaim ?? '-');

export default function EventFahPage() {
  const q = useEventFah();
  const sekarang = useSekarang(5000);
  const [jenis, setJenis] = useState<string | undefined>();
  const kc = urlKafkaConsole();
  const events = (q.data?.events ?? []).filter((e) => !jenis || jenisDari(e) === jenis);
  const gagal = q.data ? (Object.entries(q.data.status) as [SumberEvent, boolean][]).filter(([, ok]) => !ok).map(([n]) => n) : [];

  return (
    <Halaman
      judul="Event FAH"
      deskripsi="Jurnal dan event yang sudah dipublikasikan ke Kafka oleh sertifikat-ijk dan klaim (dari tabel outbox) – siap dikonsumsi FAH."
      jejak={[{ title: 'Monitor' }]}
      aksi={
        kc ? (
          <a href={kc} target="_blank" rel="noreferrer"><Button icon={<ExportOutlined />}>Buka Kafka Console</Button></a>
        ) : (
          <Tooltip title="Set VITE_KAFKA_CONSOLE_URL (npm run dev) atau buka dari Route portal-*">
            <Button icon={<ExportOutlined />} disabled>Buka Kafka Console</Button>
          </Tooltip>
        )
      }
    >
      {gagal.length > 0 && (
        <Alert type="warning" showIcon title={`Sumber event tidak tersedia: ${gagal.join(', ')}`} description="Event dari sumber lain tetap ditampilkan." />
      )}
      <Card>
        <FilterStatus
          pilihan={JENIS.map((j) => ({ value: j, label: LABEL_JENIS[j] }))}
          value={jenis}
          onChange={setJenis}
          extra={
            <Space size={8}>
              <Badge status={q.isFetching ? 'processing' : 'success'} />
              <SyncOutlined spin={q.isFetching} aria-hidden />
              <Typography.Text type="secondary">
                Auto-refresh 5 dtk{q.dataUpdatedAt ? ` · diperbarui ${dayjs(q.dataUpdatedAt).from(sekarang)}` : ''}
              </Typography.Text>
            </Space>
          }
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<OutboxEvent>
          rowKey="eventId"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={events}
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          locale={{ emptyText: 'Belum ada event. Event muncul setelah permohonan disetujui, tagihan dibayar atau klaim diputus.' }}
          expandable={{
            expandRowByClick: true,
            expandedRowRender: (e) => (
              <Space orientation="vertical" style={{ width: '100%' }}>
                {barisDari(e).length > 0 && (
                  <Table<BarisJurnal>
                    size="small"
                    rowKey={(b) => `${b.posisi}-${b.coa}`}
                    pagination={false}
                    dataSource={barisDari(e)}
                    columns={[
                      { title: 'Posisi', dataIndex: 'posisi', width: 80, render: (v) => (v === 'D' ? 'Debit' : 'Kredit') },
                      { title: 'COA', dataIndex: 'coa', width: 120 },
                      { title: 'Akun', dataIndex: 'namaAkun', render: (v) => v ?? '-' },
                      { title: 'Jumlah', dataIndex: 'jumlah', align: 'right', render: formatRupiah },
                    ]}
                  />
                )}
                <Descriptions size="small" column={{ xs: 1, md: 3 }}>
                  <Descriptions.Item label="Event ID"><Typography.Text code copyable>{e.eventId}</Typography.Text></Descriptions.Item>
                  <Descriptions.Item label="Correlation ID">{e.correlationId ? <Typography.Text code copyable>{e.correlationId}</Typography.Text> : '-'}</Descriptions.Item>
                  <Descriptions.Item label="Waktu">{formatWaktu(e.occurredAt)}</Descriptions.Item>
                </Descriptions>
              </Space>
            ),
          }}
          columns={[
            { title: 'Waktu', dataIndex: 'occurredAt', width: 140, render: (v) => <Tooltip title={formatWaktu(v)}>{dayjs(v).from(sekarang)}</Tooltip> },
            { title: 'Topic', dataIndex: 'topic', render: (v: string) => <NadaTag nada={v.startsWith('fah.') ? 'merek' : 'netral'}>{v}</NadaTag> },
            { title: 'Event', dataIndex: 'eventType' },
            { title: 'Jenis Jurnal', key: 'jenis', render: (_, e) => { const j = jenisDari(e); return j ? <b>{LABEL_JENIS[j] ?? j}</b> : '-'; } },
            { title: 'Referensi', key: 'ref', render: (_, e) => referensiDari(e) },
            { title: 'Sumber', dataIndex: 'source' },
            { title: 'Jumlah', key: 'jumlah', align: 'right', render: (_, e) => { const j = jumlahDari(e); return j == null ? '-' : <b>{formatRupiah(j)}</b>; } },
          ]}
        />
      </Card>
    </Halaman>
  );
}
