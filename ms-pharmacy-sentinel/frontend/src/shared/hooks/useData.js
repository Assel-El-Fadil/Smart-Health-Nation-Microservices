import { useEffect, useState } from 'react';
import { request } from '../api/request';

export default function useData(path, token) {
  const [state, setState] = useState({ loading: true });
  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    request(path, { token, signal: controller.signal })
      .then((data) => setState({ data }))
      .catch((error) => {
        if (!controller.signal.aborted) setState({ error: error.message });
      });
    return () => controller.abort();
  }, [path, token]);
  return state;
}
