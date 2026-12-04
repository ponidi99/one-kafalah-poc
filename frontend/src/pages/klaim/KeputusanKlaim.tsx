import { App } from 'antd';
import { pesanError } from '../../api/client';
import { useSelesaikanTugasKlaim } from '../../api/klaim';
import type { TugasKlaim } from '../../api/types';
import TombolKeputusan from '../../components/TombolKeputusan';
import { formatRupiah, labelJabatan, labelStatus } from '../../utils/format';

/** Setuju / Tolak satu tugas klaim (pemrakarsa / pemutus). */
export default function KeputusanKlaim({ tugas, size }: { tugas: TugasKlaim; size?: 'small' | 'middle' | 'large' }) {
  const { message } = App.useApp();
  const selesai = useSelesaikanTugasKlaim();
  return (
    <TombolKeputusan
      objek={`klaim ${tugas.nomorKlaim}`}
      ringkasan={<>Level {tugas.level} ({labelJabatan(tugas.jabatan)}) · nilai klaim <b>{formatRupiah(tugas.nilaiKlaim)}</b></>}
      size={size}
      memuat={selesai.isPending}
      kirim={(k) =>
        selesai.mutateAsync({ taskId: tugas.taskId, ...k }).then(
          (r) =>
            message.success(
              `${tugas.nomorKlaim}: ${k.keputusan === 'SETUJU' ? 'disetujui' : 'ditolak'} level ${tugas.level} – ${labelStatus(r.statusKlaim)}${r.nomorSk ? ` · SK ${r.nomorSk}` : ''}`,
            ),
          (e) => {
            message.error(pesanError(e));
            throw e;
          },
        )
      }
    />
  );
}
