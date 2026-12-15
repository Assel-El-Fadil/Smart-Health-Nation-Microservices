import { useEffect, useReducer } from 'react';

const updateKey = 'pharmacy:sales-import-updated';

export function notifySalesImport(batchId) {
  try {
    localStorage.setItem(updateKey, batchId);
  } catch {
    // Views still refresh when revisited if storage is unavailable.
  }
}

export default function useSalesRefresh() {
  const [revision, refresh] = useReducer(value => value + 1, 0);

  useEffect(() => {
    function onStorage(event) {
      if (event.key === updateKey && event.newValue) refresh();
    }

    function onVisibility() {
      if (document.visibilityState === 'visible') refresh();
    }

    function onPageShow(event) {
      if (event.persisted) refresh();
    }

    window.addEventListener('storage', onStorage);
    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('pageshow', onPageShow);
    return () => {
      window.removeEventListener('storage', onStorage);
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('pageshow', onPageShow);
    };
  }, []);

  return [revision, refresh];
}
