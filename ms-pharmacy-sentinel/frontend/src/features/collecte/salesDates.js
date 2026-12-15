const moroccanDate = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Africa/Casablanca' });

export function salesDay(daysAgo = 0) {
  const date = new Date(`${moroccanDate.format(new Date())}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() - daysAgo);
  return date.toISOString().slice(0, 10);
}
