export const pharmacyLabels = {
  fr: {
    locale: "fr-MA", duty: "De garde", until: "jusqu’au", unknown: "Horaires non fournis",
    loading: "Chargement…", empty: "Aucune pharmacie ne correspond aux filtres.",
    unavailable: "Pharmacy Sentinel est momentanément indisponible. Réessayez dans un instant.",
    map: "Carte des pharmacies",
  },
  ar: {
    locale: "ar-MA", duty: "مناوبة", until: "حتى", unknown: "أوقات العمل غير متوفرة",
    loading: "جارٍ التحميل…", empty: "لا توجد صيدلية تطابق معايير البحث.",
    unavailable: "خدمة الصيدليات غير متاحة مؤقتًا. حاول مرة أخرى بعد قليل.",
    map: "خريطة الصيدليات",
  },
  darija: {
    locale: "ar-MA", duty: "ديال الحراسة", until: "حتى", unknown: "أوقات الخدمة ما متوفرينش",
    loading: "كنحمّلو…", empty: "ما لقينا حتى صيدلية بهاد الاختيارات.",
    unavailable: "خدمة الصيدليات ما خداماش دابا. عاود جرّب من بعد شوية.",
    map: "خريطة الصيدليات",
  },
  zgh: {
    locale: "zgh-MA", duty: "ⵏ ⵓⵄⵙⵙⵓ", until: "ⴰⵔ", unknown: "ⵓⵔ ⵍⵍⵉⵏ ⵉⵎⵉⵣⵉⵣⵏ ⵏ ⵓⵔⵣⴰⵎ",
    loading: "ⴰⵣⴷⴰⵎ…", empty: "ⵓⵔ ⵜⵍⵍⵉ ⵜⵎⵙⵙⵉⵔⵜ ⵉⵎⵙⴰⵙⴰⵏ ⴷ ⵓⵔⵣⵣⵓ.",
    unavailable: "ⵓⵔ ⵜⵍⵍⵉ ⵜⵡⵓⵔⵉ ⵏ ⵜⵎⵙⵙⵉⵔⵉⵏ ⴷⵖⵉ. ⴰⵍⵙ ⴰⵔⵎ ⵎⴱⵄⴷ.",
    map: "ⵜⴰⴽⴰⵕⴹⴰ ⵏ ⵜⵎⵙⵙⵉⵔⵉⵏ",
  },
};

export function dutyText(language: keyof typeof pharmacyLabels, until?: string | null) {
  const labels = pharmacyLabels[language];
  const end = until ? Date.parse(until) : NaN;
  if (!Number.isFinite(end)) return labels.duty;
  const date = new Intl.DateTimeFormat(labels.locale, {
    timeZone: "Africa/Casablanca", day: "2-digit", month: "2-digit", year: "numeric",
    hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).format(end);
  return `${labels.duty} · ${labels.until} ${date}`;
}
