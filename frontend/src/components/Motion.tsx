import { useEffect, useRef } from 'react';

/**
 * Publica o progresso de rolagem como variaveis CSS (--scroll-page e --scroll-hero)
 * e marca a navegacao quando a pagina saiu do topo. Um unico listener passivo + rAF.
 */
export function ScrollProgress() {
  const bar = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const root = document.documentElement;
    let frame = 0;
    const update = () => {
      frame = 0;
      const max = root.scrollHeight - window.innerHeight;
      const page = max > 0 ? window.scrollY / max : 0;
      const hero = Math.min(1, window.scrollY / window.innerHeight);
      root.style.setProperty('--scroll-page', page.toFixed(4));
      root.style.setProperty('--scroll-hero', hero.toFixed(4));
      root.classList.toggle('is-scrolled', window.scrollY > 8);
      if (bar.current) bar.current.style.transform = `scaleX(${page})`;
    };
    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(update);
    };
    update();
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', onScroll);
    return () => {
      window.removeEventListener('scroll', onScroll);
      window.removeEventListener('resize', onScroll);
      cancelAnimationFrame(frame);
    };
  }, []);
  return <div ref={bar} className="scroll-progress" aria-hidden="true" />;
}

