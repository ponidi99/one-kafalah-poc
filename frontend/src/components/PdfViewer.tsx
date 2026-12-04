// Preview PDF di iframe + tombol Unduh (docs/07 §4). PDF diambil sebagai Blob (axios) lalu ditampilkan lewat object URL.
import { DownloadOutlined, ExportOutlined, ReloadOutlined } from '@ant-design/icons';
import { Alert, Button, Skeleton, Space } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { useEffect, useMemo } from 'react';
import { pesanError } from '../api/client';
import { WARNA } from '../theme';

interface Props {
  /** Kunci cache unik per dokumen. */
  queryKey: unknown[];
  ambil: () => Promise<Blob>;
  namaBerkas: string;
  judul: string;
  tinggi?: number;
}

export default function PdfViewer({ queryKey, ambil, namaBerkas, judul, tinggi = 640 }: Props) {
  const q = useQuery({ queryKey: ['pdf', ...queryKey], queryFn: ambil, staleTime: 60_000, retry: false });
  const url = useMemo(() => (q.data ? URL.createObjectURL(new Blob([q.data], { type: 'application/pdf' })) : null), [q.data]);
  useEffect(() => () => { if (url) URL.revokeObjectURL(url); }, [url]);

  if (q.isLoading) return <Skeleton.Node active style={{ width: '100%', height: tinggi }} />;
  if (q.isError || !url)
    return (
      <Alert
        type="error"
        showIcon
        title="PDF tidak dapat dimuat"
        description={q.isError ? pesanError(q.error) : undefined}
        action={<Button icon={<ReloadOutlined />} onClick={() => void q.refetch()}>Coba lagi</Button>}
      />
    );
  return (
    <Space orientation="vertical" size={12} style={{ width: '100%' }}>
      <Space wrap>
        <a href={url} download={namaBerkas}>
          <Button type="primary" icon={<DownloadOutlined />}>Unduh PDF</Button>
        </a>
        <a href={url} target="_blank" rel="noreferrer">
          <Button icon={<ExportOutlined />}>Buka di tab baru</Button>
        </a>
      </Space>
      <iframe title={judul} src={url} style={{ width: '100%', height: tinggi, border: 0, borderRadius: 10, background: WARNA.putih }} />
    </Space>
  );
}

/** "SK/JKT/202612/000001" -> "SK-JKT-202612-000001.pdf" */
export const namaPdf = (nomor: string) => `${nomor.replace(/[^\w.-]+/g, '-')}.pdf`;
