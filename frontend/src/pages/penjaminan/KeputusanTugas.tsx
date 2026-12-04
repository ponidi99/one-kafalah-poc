import { App } from 'antd';
import { pesanError } from '../../api/client';
import { useSelesaikanTugas } from '../../api/penjaminan';
import type { TugasPenjaminan } from '../../api/types';
import TombolKeputusan from '../../components/TombolKeputusan';
import { formatRupiah, labelJabatan, labelStatus } from '../../utils/format';

/** Setuju / Tolak satu tugas persetujuan penjaminan (inbox dan detail permohonan). */
export default function KeputusanTugas({ tugas, size }: { tugas: TugasPenjaminan; size?: 'small' | 'middle' | 'large' }) {
  const { message } = App.useApp();
  const selesai = useSelesaikanTugas();
  return (
    <TombolKeputusan
      objek={`permohonan ${tugas.nomorPermohonan}`}
      ringkasan={<>Level {tugas.level} ({labelJabatan(tugas.jabatan)}) · nilai penjaminan <b>{formatRupiah(tugas.nilaiPenjaminan)}</b></>}
      size={size}
      memuat={selesai.isPending}
      kirim={(k) =>
        selesai.mutateAsync({ taskId: tugas.taskId, ...k }).then(
          (r) => message.success(`${tugas.nomorPermohonan}: ${k.keputusan === 'SETUJU' ? 'disetujui' : 'ditolak'} level ${tugas.level} – status ${labelStatus(r.status)}`),
          (e) => {
            message.error(pesanError(e));
            throw e;
          },
        )
      }
    />
  );
}
