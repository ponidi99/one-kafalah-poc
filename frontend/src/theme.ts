// Identitas warna IFG (dari logo public/brand/ifg-logo.png) – satu-satunya sumber warna portal.
import type { ThemeConfig } from 'antd';

export const WARNA = {
  merah: '#E30427', // colorPrimary; teks putih di atasnya 4,9:1
  merahTua: '#B8001F', // link, tab/menu aktif, teks merah di atas putih
  merahHover: '#C9021F',
  tint: '#FDE7EA', // latar menu/baris aktif
  tintHover: '#FBD7DD',
  borderTag: '#F4B3BE',
  teks: '#1F2328',
  teksSekunder: '#5A6169',
  border: '#E3E5E8',
  latar: '#F6F7F9',
  netral: '#EEF0F2',
  ikonRedup: '#9AA1A9', // ikon empty state / langkah antre (dekoratif)
  putih: '#FFFFFF',
} as const;

/** Warna status semantik – sengaja tidak memakai merah merek (DITOLAK = marun + ikon). */
export const NADA = {
  sukses: { fg: '#1E7B4F', bg: '#E7F4ED', border: '#A9D6BE' },
  info: { fg: '#1F5C99', bg: '#E6EEF7', border: '#A9C3E0' },
  peringatan: { fg: '#9A4A0C', bg: '#FCEFE3', border: '#EBC29E' },
  gagal: { fg: '#8F0018', bg: '#F8E4E7', border: '#DFA3AE' },
  ungu: { fg: '#5B3E96', bg: '#EFEAF8', border: '#C7B8E6' },
  netral: { fg: '#3B424A', bg: WARNA.netral, border: WARNA.border },
  merek: { fg: WARNA.merahTua, bg: WARNA.tint, border: WARNA.borderTag },
} as const;
export type Nada = keyof typeof NADA;

export const antdTheme: ThemeConfig = {
  token: {
    colorPrimary: WARNA.merah,
    colorLink: WARNA.merahTua,
    colorLinkHover: WARNA.merah,
    colorLinkActive: '#8F0018',
    colorText: WARNA.teks,
    colorTextHeading: WARNA.teks,
    colorTextSecondary: WARNA.teksSekunder,
    colorBorder: WARNA.border,
    colorBorderSecondary: WARNA.border,
    colorBgLayout: WARNA.latar,
    colorFillQuaternary: WARNA.latar,
    colorSuccess: NADA.sukses.fg,
    colorInfo: NADA.info.fg,
    colorWarning: NADA.peringatan.fg,
    colorError: NADA.gagal.fg,
    colorSuccessBg: NADA.sukses.bg,
    colorSuccessBorder: NADA.sukses.border,
    colorInfoBg: NADA.info.bg,
    colorInfoBorder: NADA.info.border,
    colorWarningBg: NADA.peringatan.bg,
    colorWarningBorder: NADA.peringatan.border,
    colorErrorBg: NADA.gagal.bg,
    colorErrorBorder: NADA.gagal.border,
    borderRadius: 10,
    // docs/07 §2: Inter bila terpasang, selain itu font sistem (tanpa unduh font dari CDN).
    fontFamily: "Inter, system-ui, -apple-system, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif",
    borderRadiusLG: 14, // kartu
  },
  components: {
    Layout: { headerBg: WARNA.putih, siderBg: WARNA.putih, bodyBg: WARNA.latar, lightSiderBg: WARNA.putih,
      lightTriggerBg: WARNA.putih, lightTriggerColor: WARNA.teksSekunder, headerHeight: 64, headerPadding: '0 24px' },
    Menu: { itemSelectedBg: WARNA.tint, itemSelectedColor: WARNA.merahTua, subMenuItemSelectedColor: WARNA.merahTua,
      itemHoverBg: WARNA.latar, itemActiveBg: WARNA.tint },
    Tabs: { itemSelectedColor: WARNA.merahTua, inkBarColor: WARNA.merah, itemHoverColor: WARNA.merah, itemActiveColor: WARNA.merahTua },
    Table: { rowSelectedBg: WARNA.tint, rowSelectedHoverBg: WARNA.tintHover, headerBg: WARNA.latar },
    Button: { primaryShadow: 'none' },
    Segmented: { itemSelectedColor: WARNA.merahTua, trackBg: '#ECEEF1', trackPadding: 6 },
  },
};

/** Avatar per peran: latar / teks. */
export const AVATAR_PERAN: Record<string, { bg: string; fg: string }> = {
  MITRA: { bg: '#EEF0F2', fg: '#3B424A' },
  MAKER_CABANG: { bg: '#FDE7EA', fg: '#B8001F' },
  CHECKER_CABANG: { bg: '#FCE5DC', fg: '#9A2E12' },
  KEPALA_CABANG: { bg: '#F9DCE2', fg: '#8F0018' },
  KEPALA_WILAYAH: { bg: '#EFE7E3', fg: '#5C4033' },
  DIREKSI: { bg: '#1F2328', fg: '#FFFFFF' },
  PEMRAKARSA_KLAIM: { bg: '#E9ECEF', fg: '#2E3A46' },
  PEMUTUS_CABANG: { bg: '#E9ECEF', fg: '#2E3A46' },
  PEMUTUS_WILAYAH: { bg: '#E9ECEF', fg: '#2E3A46' },
  ADMIN_KONFIGURASI: { bg: '#EEF0F2', fg: '#3B424A' },
  APPROVER_KONFIGURASI: { bg: '#EEF0F2', fg: '#3B424A' },
};
