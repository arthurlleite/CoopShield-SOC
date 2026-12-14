import { Component, Suspense, lazy, useState, type ReactNode } from 'react';

export const GlobeScene = lazy(() => import('./GlobeScene'));
export const NetworkScene = lazy(() => import('./NetworkScene'));

function hasWebGL(): boolean {
  try {
    const canvas = document.createElement('canvas');
    return Boolean(canvas.getContext('webgl2') ?? canvas.getContext('webgl'));
  } catch {
    return false;
  }
}

class Boundary extends Component<{ fallback: ReactNode; children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  render() {
    return this.state.failed ? this.props.fallback : this.props.children;
  }
}

/** Renderiza uma cena 3D sob demanda, com fallback se nao houver WebGL ou se algo falhar. */
export function SceneSlot({ fallback, children }: { fallback: ReactNode; children: ReactNode }) {
  const [supported] = useState(hasWebGL);
  if (!supported) return <>{fallback}</>;
  return (
    <Boundary fallback={fallback}>
      <Suspense fallback={fallback}>{children}</Suspense>
    </Boundary>
  );
}
