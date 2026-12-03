import { useEffect, useState } from 'react';

// Hash routes (#/mine) work on any static host, GitHub Pages included,
// and on the Java server, which only has to serve index.html.

const read = () => {
  const raw = window.location.hash.replace(/^#/, '') || '/';
  const [path, query = ''] = raw.split('?');
  return { path, query: new URLSearchParams(query) };
};

export function useRoute() {
  const [route, setRoute] = useState(read);
  useEffect(() => {
    const onChange = () => {
      setRoute(read());
      window.scrollTo({ top: 0 });
    };
    window.addEventListener('hashchange', onChange);
    return () => window.removeEventListener('hashchange', onChange);
  }, []);
  return route;
}

export function go(path) {
  if (window.location.hash !== '#' + path) window.location.hash = path;
}
