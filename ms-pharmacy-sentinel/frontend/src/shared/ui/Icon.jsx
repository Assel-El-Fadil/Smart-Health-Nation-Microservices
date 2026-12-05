import React from 'react';

export default function Icon({ name }) {
  const paths = {
    plus: 'M12 5v14M5 12h14',
    shop: 'M3 10l2-6h14l2 6M3 10a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0M5 13v7h14v-7M10 20v-5h4v5',
    arrow: 'M5 12h14m-6-6 6 6-6 6',
    search: 'M21 21l-4-4M19 11a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z',
    pin: 'M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0ZM15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z',
  };
  return <svg className="icon" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round"><path d={paths[name]} /></svg>;
}
