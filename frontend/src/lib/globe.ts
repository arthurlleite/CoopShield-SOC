/** Dados genericos que o globo 3D sabe desenhar. */
export interface GeoPoint {
  lat: number;
  lon: number;
}

export type ArcTone = 'hostile' | 'legit' | 'live';

export interface GlobeArc {
  id: string;
  from: GeoPoint;
  to: GeoPoint;
  tone: ArcTone;
  /** 0..1: espessura e velocidade do pulso. */
  weight: number;
}

export interface GlobeHotspot {
  id: string;
  lat: number;
  lon: number;
  /** 0..1: altura da coluna de luz. */
  intensity: number;
}

export interface GlobeData {
  arcs: GlobeArc[];
  hotspots: GlobeHotspot[];
  /** Destaca a sede da cooperativa ficticia (modo cenario). */
  showHq: boolean;
  /** Gira continuamente para mostrar o mundo (modo ao vivo). */
  spin: boolean;
}
