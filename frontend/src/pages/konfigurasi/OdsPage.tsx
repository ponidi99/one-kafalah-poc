import { DatabaseOutlined, SearchOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Descriptions, Input, Space, Table, Typography } from 'antd';
import { useState } from 'react';
import { Link } from 'react-router';
import { pesanError } from '../../api/client';
import { useKoneksiList, useOds } from '../../api/konfigurasi';
import type { OdsNasabah } from '../../api/types';
import Halaman from '../../layout/Halaman';
import { formatRupiah, formatWaktu, NadaTag } from '../../utils/format';

type Nasabah = OdsNasabah['data'][number];
const ASAL: Record<string, string> = { EX_JPAS: 'Ex-JPAS', EX_JSR: 'Ex-JSR', BARU: 'Baru' };

export default function OdsPage() {
  const [input, setInput] = useState('3273011505850001');
  const [nik, setNik] = useState<string | undefined>('3273011505850001');
  const q = useOds(nik);
  const ods = useKoneksiList().data?.find((k) => k.kode === 'ODS_SOURCE');
  const nikValid = !input || /^\d{16}$/.test(input);
  // NIK sama → ambil ulang (mis. setelah sumber ODS diganti).
  const cek = () => ((input || undefined) === nik ? void q.refetch() : setNik(input || undefined));

  return (
    <Halaman
      judul="Cek Data Existing (ODS)"
      deskripsi="Membaca data nasabah existing dari basis data ODS yang aktif di Connection Registry – sumber bisa diganti tanpa restart."
      jejak={[{ title: 'Konfigurasi' }]}
    >
      <Card>
        <Space orientation="vertical" size={16} style={{ width: '100%' }}>
          <Space wrap size={[24, 12]} align="center">
            <Space size={8} align="center">
              <DatabaseOutlined style={{ fontSize: 22 }} aria-hidden />
              <Typography.Text type="secondary">Sumber data aktif:</Typography.Text>
              {q.data ? <NadaTag nada="merek" style={{ fontSize: 16, padding: '4px 12px' }}>{q.data.sumber}</NadaTag> : <Typography.Text>-</Typography.Text>}
            </Space>
            {ods && (
              <Descriptions size="small" column={{ xs: 1, md: 3 }} style={{ flex: 1 }}>
                <Descriptions.Item label="Koneksi">ODS_SOURCE v{ods.versi}</Descriptions.Item>
                <Descriptions.Item label="URL"><Typography.Text code>{ods.url}</Typography.Text></Descriptions.Item>
                <Descriptions.Item label="Diubah">{ods.diubahOleh ?? '-'} · {formatWaktu(ods.diubahPada)}</Descriptions.Item>
              </Descriptions>
            )}
            <Link to="/konfigurasi/koneksi">Ubah di Connection Registry</Link>
          </Space>
          <Space.Compact style={{ maxWidth: 520, width: '100%' }}>
            <Input
              allowClear
              aria-label="NIK nasabah"
              placeholder="NIK 16 digit (kosongkan untuk semua)"
              value={input}
              status={nikValid ? undefined : 'error'}
              onChange={(e) => setInput(e.target.value.replace(/\D/g, ''))}
              onPressEnter={() => nikValid && cek()}
              maxLength={16}
            />
            <Button type="primary" icon={<SearchOutlined />} disabled={!nikValid} loading={q.isFetching} onClick={cek}>
              Cek Data
            </Button>
          </Space.Compact>
          {!nikValid && <Typography.Text type="danger">NIK harus 16 digit angka.</Typography.Text>}
          {q.isError && <Alert type="error" showIcon title="ODS tidak dapat dibaca" description={pesanError(q.error)} />}
          <Table<Nasabah>
            rowKey={(r) => `${r.nik}-${r.nomorSertifikat}`}
            size="middle"
            loading={q.isLoading}
            dataSource={q.data?.data ?? []}
            pagination={false}
            locale={{ emptyText: nik ? `Tidak ada data untuk NIK ${nik} di ${q.data?.sumber ?? 'ODS'}` : 'Tidak ada data' }}
            columns={[
              { title: 'NIK', dataIndex: 'nik' },
              { title: 'Nama', dataIndex: 'nama', render: (v) => <b>{v}</b> },
              { title: 'Produk', dataIndex: 'produk' },
              { title: 'Nomor Sertifikat', dataIndex: 'nomorSertifikat' },
              { title: 'Kolektibilitas', dataIndex: 'kolektibilitas', align: 'center' },
              { title: 'Asal Data', dataIndex: 'asalData', render: (v) => <NadaTag nada="netral">{ASAL[v] ?? v}</NadaTag> },
              { title: 'Outstanding', dataIndex: 'outstanding', align: 'right', render: (v) => <b>{formatRupiah(v)}</b> },
            ]}
          />
        </Space>
      </Card>
    </Halaman>
  );
}
