// PDF minimal (satu halaman, Helvetica) untuk mock MSW – hanya agar preview/unduh PDF bisa dicoba tanpa backend.
const esc = (t: string) => t.replace(/[\\()]/g, (c) => `\\${c}`).replace(/[^\x20-\x7E]/g, '-');

export function pdfSederhana(judul: string, baris: string[]): Blob {
  const teks = [
    'BT /F1 18 Tf 56 780 Td', `(${esc(judul)}) Tj`, '/F1 11 Tf',
    ...baris.flatMap((b) => ['0 -22 Td', `(${esc(b)}) Tj`]),
    '0 -40 Td', '(Dokumen MOCK POC - data dummy, bukan dari backend) Tj', 'ET',
  ].join('\n');
  const obj = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>',
    `<< /Length ${teks.length} >>\nstream\n${teks}\nendstream`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  let out = '%PDF-1.4\n';
  const offset: number[] = [];
  obj.forEach((o, i) => {
    offset.push(out.length);
    out += `${i + 1} 0 obj\n${o}\nendobj\n`;
  });
  const xref = out.length;
  out += `xref\n0 ${obj.length + 1}\n0000000000 65535 f \n`;
  out += offset.map((o) => `${String(o).padStart(10, '0')} 00000 n \n`).join('');
  out += `trailer\n<< /Size ${obj.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF`;
  return new Blob([out], { type: 'application/pdf' });
}
