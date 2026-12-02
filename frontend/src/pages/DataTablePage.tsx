import { useQuery } from '@tanstack/react-query';
import { Alert, Card, Table, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import type { ReactNode } from 'react';
import { pesanError } from '../api/client';

interface Props<T> {
  judul: string;
  keterangan?: ReactNode;
  queryKey: unknown[];
  queryFn: () => Promise<T[]>;
  columns: ColumnsType<T>;
  rowKey: (keyof T & string) | ((r: T) => string);
  refetchInterval?: number;
  extra?: ReactNode;
}

/** Kerangka halaman daftar: judul + tabel dari TanStack Query. Halaman lengkap dibangun di C2–C4. */
export default function DataTablePage<T extends object>(p: Props<T>) {
  const q = useQuery({ queryKey: p.queryKey, queryFn: p.queryFn, refetchInterval: p.refetchInterval });
  return (
    <Card title={<Typography.Title level={4} style={{ margin: 0 }}>{p.judul}</Typography.Title>} extra={p.extra}>
      {p.keterangan && <Typography.Paragraph type="secondary">{p.keterangan}</Typography.Paragraph>}
      {q.isError && <Alert type="error" showIcon title={pesanError(q.error)} style={{ marginBottom: 16 }} />}
      <Table<T>
        rowKey={p.rowKey}
        loading={q.isLoading}
        dataSource={q.data ?? []}
        columns={p.columns}
        size="middle"
        pagination={{ pageSize: 10, hideOnSinglePage: true }}
        locale={{ emptyText: 'Belum ada data' }}
      />
    </Card>
  );
}
