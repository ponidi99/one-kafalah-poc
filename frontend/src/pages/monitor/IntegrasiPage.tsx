import { Alert, Card, Col, Descriptions, Row, Table, Tag, Typography } from 'antd';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { useIntegrationLog } from '../../api/monitor';
import type { IntegrationLog } from '../../api/types';
import { JsonBlok } from '../../components/JsonDiff';
import FilterStatus from '../../layout/FilterStatus';
import Halaman from '../../layout/Halaman';
import { formatWaktu, NadaTag, StatusTag } from '../../utils/format';

const KODE = ['IFG_ID', 'ODS_SOURCE', 'FAH_TOPIC'];
const UKURAN = 10;

export default function IntegrasiPage() {
  const [kode, setKode] = useState<string | undefined>();
  const [hasil, setHasil] = useState<string | undefined>();
  const [page, setPage] = useState(0);
  const q = useIntegrationLog({ kode, sukses: hasil === undefined ? undefined : hasil === 'SUKSES', page, limit: UKURAN });

  return (
    <Halaman
      judul="Log Integrasi"
      deskripsi="Setiap panggilan ke IFG ID, ODS dan uji koneksi: endpoint yang benar-benar dipakai, hasil dan latensi. Diperbarui tiap 5 detik."
      jejak={[{ title: 'Monitor' }]}
    >
      <Card>
        <FilterStatus
          pilihan={KODE.map((k) => ({ value: k, label: k }))}
          value={kode}
          onChange={(v) => { setKode(v); setPage(0); }}
          extra={
            <>
              {['SUKSES', 'GAGAL'].map((s) => (
                <Tag.CheckableTag key={s} checked={hasil === s} onChange={(c) => { setHasil(c ? s : undefined); setPage(0); }}>
                  {s === 'SUKSES' ? 'Sukses' : 'Gagal'}
                </Tag.CheckableTag>
              ))}
              <Typography.Text type="secondary">{q.data ? `${q.data.total} panggilan` : ''}</Typography.Text>
            </>
          }
        />
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<IntegrationLog>
          rowKey="id"
          size="middle"
          sticky
          loading={q.isLoading}
          dataSource={q.data?.data ?? []}
          pagination={{ current: page + 1, pageSize: UKURAN, total: q.data?.total ?? 0, onChange: (p) => setPage(p - 1), showSizeChanger: false, hideOnSinglePage: true }}
          locale={{ emptyText: 'Belum ada panggilan integrasi' }}
          expandable={{
            expandRowByClick: true,
            expandedRowRender: (r) => (
              <Row gutter={16}>
                <Col xs={24} lg={12}><Typography.Text strong>Request</Typography.Text><JsonBlok nilai={r.requestBody} /></Col>
                <Col xs={24} lg={12}><Typography.Text strong>Response</Typography.Text><JsonBlok nilai={r.responseBody} /></Col>
                <Col span={24}>
                  <Descriptions size="small" style={{ marginTop: 8 }}>
                    <Descriptions.Item label="Correlation ID">{r.correlationId ? <Typography.Text code copyable>{r.correlationId}</Typography.Text> : '-'}</Descriptions.Item>
                  </Descriptions>
                </Col>
              </Row>
            ),
          }}
          columns={[
            { title: 'Waktu', dataIndex: 'waktu', width: 190, render: formatWaktu },
            { title: 'Koneksi', dataIndex: 'kodeKoneksi', render: (v) => <NadaTag nada="netral">{v}</NadaTag> },
            { title: 'Metode', dataIndex: 'metode' },
            { title: 'Endpoint', dataIndex: 'endpoint', ellipsis: { showTitle: true }, render: (v) => <Typography.Text code>{v}</Typography.Text> },
            { title: 'Hasil', dataIndex: 'sukses', render: (v: boolean, r) => <>{<StatusTag status={v ? 'SUKSES' : 'GAGAL'} />}{r.httpStatus ? <Typography.Text type="secondary"> HTTP {r.httpStatus}</Typography.Text> : null}</> },
            { title: 'Latensi', dataIndex: 'latencyMs', align: 'right', render: (v) => <b>{v} ms</b> },
          ]}
        />
      </Card>
    </Halaman>
  );
}
