import { CheckOutlined, CloseOutlined } from '@ant-design/icons';
import { App, Button, Input, Modal, Space, Typography } from 'antd';
import { useState } from 'react';
import { pesanError } from '../../api/client';
import { useSelesaikanTugas } from '../../api/penjaminan';
import type { KeputusanTugas as Keputusan, TugasPenjaminan } from '../../api/types';
import { formatRupiah, labelJabatan, labelStatus } from '../../utils/format';

/** Tombol Setuju / Tolak + modal catatan untuk satu tugas persetujuan (dipakai di inbox dan detail permohonan). */
export default function KeputusanTugas({ tugas, size }: { tugas: TugasPenjaminan; size?: 'small' | 'middle' | 'large' }) {
  const { message } = App.useApp();
  const selesai = useSelesaikanTugas();
  const [keputusan, setKeputusan] = useState<Keputusan['keputusan'] | null>(null);
  const [catatan, setCatatan] = useState('');
  const tolak = keputusan === 'TOLAK';

  const tutup = () => {
    setKeputusan(null);
    setCatatan('');
  };

  const kirim = () => {
    if (!keputusan) return;
    selesai.mutate(
      { taskId: tugas.taskId, keputusan, catatan: catatan.trim() || undefined },
      {
        onSuccess: (r) => {
          message.success(`${tugas.nomorPermohonan}: ${keputusan === 'SETUJU' ? 'disetujui' : 'ditolak'} level ${tugas.level} – status ${labelStatus(r.status)}`);
          tutup();
        },
        onError: (e) => message.error(pesanError(e)),
      },
    );
  };

  return (
    <>
      <Space>
        <Button type="primary" size={size} icon={<CheckOutlined />} onClick={() => setKeputusan('SETUJU')}>Setuju</Button>
        <Button danger variant="outlined" size={size} icon={<CloseOutlined />} onClick={() => setKeputusan('TOLAK')}>Tolak</Button>
      </Space>
      <Modal
        open={!!keputusan}
        title={`${tolak ? 'Tolak' : 'Setujui'} permohonan ${tugas.nomorPermohonan}`}
        okText={tolak ? 'Tolak' : 'Setuju'}
        okButtonProps={{ danger: tolak, disabled: tolak && !catatan.trim(), loading: selesai.isPending }}
        cancelText="Batal"
        onOk={kirim}
        onCancel={tutup}
        destroyOnHidden
      >
        <Typography.Paragraph>
          Level {tugas.level} ({labelJabatan(tugas.jabatan)}) · nilai penjaminan <b>{formatRupiah(tugas.nilaiPenjaminan)}</b>
        </Typography.Paragraph>
        <Input.TextArea
          autoFocus
          rows={3}
          maxLength={500}
          showCount
          value={catatan}
          onChange={(e) => setCatatan(e.target.value)}
          placeholder={tolak ? 'Alasan penolakan (wajib)' : 'Catatan (opsional)'}
        />
      </Modal>
    </>
  );
}
