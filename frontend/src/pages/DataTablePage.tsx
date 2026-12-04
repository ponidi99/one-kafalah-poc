import { useQuery } from '@tanstack/react-query';
import { Alert, Card, Table } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import type { ReactNode } from 'react';
import { pesanError } from '../api/client';
import Halaman from '../layout/Halaman';

interface Props<T> {
  judul: string;
  keterangan?: ReactNode;
  queryKey: unknown[];
  queryFn: () => Promise<T[]>;
  columns: ColumnsType<T>;
  rowKey: (keyof T & string) | ((r: T) => string);
  refetchInterval?: number;
  extra?: ReactNode;
  /** Grup menu untuk breadcrumb, mis. 'Monitor'. */
  grup?: string;
}

/** Kerangka halaman daftar: judul + tabel dari TanStack Query. */
export default function DataTablePage<T extends object>(p: Props<T>) {
  const q = useQuery({ queryKey: p.queryKey, queryFn: p.queryFn, refetchInterval: p.refetchInterval });
  return (
    <Halaman judul={p.judul} deskripsi={p.keterangan} jejak={p.grup ? [{ title: p.grup }] : undefined} aksi={p.extra}>
      <Card>
        {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
        <Table<T>
          rowKey={p.rowKey}
          loading={q.isLoading}
          dataSource={q.data ?? []}
          columns={p.columns}
          size="middle"
          sticky
          pagination={{ pageSize: 10, hideOnSinglePage: true }}
          locale={{ emptyText: 'Belum ada data' }}
        />
      </Card>
    </Halaman>
  );
}
