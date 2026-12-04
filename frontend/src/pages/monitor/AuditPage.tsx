import { Alert, Card, Descriptions, Input, Select, Table, Typography } from 'antd';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { useAudit } from '../../api/monitor';
import type { AuditTrail } from '../../api/types';
import { DUMMY_USERS } from '../../auth/users';
import JsonDiff from '../../components/JsonDiff';
import Halaman from '../../layout/Halaman';
import { useDebounced } from '../../utils/useDebounced';
import { formatWaktu, NadaTag } from '../../utils/format';

const ENTITAS = ['PKS', 'MATRIKS', 'KONEKSI', 'PERMOHONAN', 'SISTEM'];
const UKURAN = 10;

export default function AuditPage() {
  const [entitas, setEntitas] = useState<string | undefined>();
  const [user, setUser] = useState<string | undefined>();
  const [aksiInput, setAksiInput] = useState('');
  const aksi = useDebounced(aksiInput.trim().toUpperCase(), 400);
  const [page, setPage] = useState(0);
  const q = useAudit({ entitas, user, aksi: aksi || undefined, page, size: UKURAN });
  const ganti = <T,>(set: (v: T) => void) => (v: T) => {
    set(v);
    setPage(0);
  };

  return (
    <Halaman
      judul="Audit Trail"
      deskripsi="Siapa mengubah apa dan kapan – konfigurasi, keputusan persetujuan dan permohonan. Klik baris untuk melihat sebelum/sesudah."
      jejak={[{ title: 'Monitor' }]}
    >
      <Card>
        <div className="okp-filter">
          <Select allowClear placeholder="Semua entitas" style={{ width: 180 }} value={entitas} onChange={ganti(setEntitas)} options={ENTITAS.map((e) => ({ value: e, label: e }))} />
          <Select
            allowClear
            showSearch
            placeholder="Semua pengguna"
            style={{ width: 200 }}
            value={user}
            onChange={ganti(setUser)}
            options={[...DUMMY_USERS.map((u) => ({ value: u.user, label: u.user })), { value: 'seed', label: 'seed' }]}
          />
          <Input allowClear placeholder="Aksi, mis. APPROVE" style={{ width: 200 }} value={aksiInput} onChange={(e) => { setAksiInput(e.target.value); setPage(0); }} aria-label="Filter aksi" />
          <div style={{ flex: 1 }} />
          <Typography.Text type="secondary">{q.data ? `${q.data.total} catatan` : ''}</Typography.Text>
        </div>
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<AuditTrail>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={q.data?.data ?? []}
          pagination={{ current: page + 1, pageSize: UKURAN, total: q.data?.total ?? 0, onChange: (p) => setPage(p - 1), showSizeChanger: false, hideOnSinglePage: true }}
          locale={{ emptyText: 'Belum ada catatan audit' }}
          expandable={{
            expandRowByClick: true,
            expandedRowRender: (r) => (
              <>
                <JsonDiff sebelum={r.sebelum} sesudah={r.sesudah} />
                {r.correlationId && (
                  <Descriptions size="small" style={{ marginTop: 8 }}>
                    <Descriptions.Item label="Correlation ID"><Typography.Text code copyable>{r.correlationId}</Typography.Text></Descriptions.Item>
                  </Descriptions>
                )}
              </>
            ),
          }}
          columns={[
            { title: 'Waktu', dataIndex: 'waktu', width: 190, render: formatWaktu },
            { title: 'Pengguna', dataIndex: 'user', render: (v) => <b>{v}</b> },
            { title: 'Aksi', dataIndex: 'aksi', render: (v) => <NadaTag nada={/TOLAK|REJECT|GAGAL/i.test(v) ? 'gagal' : /SETUJU|APPROVE/i.test(v) ? 'sukses' : 'netral'}>{v}</NadaTag> },
            { title: 'Entitas', dataIndex: 'entitas' },
            { title: 'Referensi', dataIndex: 'entitasId' },
          ]}
        />
      </Card>
    </Halaman>
  );
}
