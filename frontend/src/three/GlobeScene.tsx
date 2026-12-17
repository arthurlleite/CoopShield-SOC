import { Stars } from '@react-three/drei';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { useEffect, useMemo, useRef } from 'react';
import * as THREE from 'three';
import landPoints from '../data/land-points.json';
import { HQ } from '../lib/geo';
import type { ArcTone, GlobeArc, GlobeData, GlobeHotspot } from '../lib/globe';

const R = 1;

let glow: THREE.CanvasTexture | null = null;

/** Halo radial suave (gerado uma vez): da o brilho sem pos-processamento. */
function glowTexture(): THREE.CanvasTexture {
  if (glow) return glow;
  const size = 64;
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = size;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    const g = ctx.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
    g.addColorStop(0, 'rgba(255,255,255,1)');
    g.addColorStop(0.25, 'rgba(255,255,255,0.45)');
    g.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, size, size);
  }
  glow = new THREE.CanvasTexture(canvas);
  return glow;
}

function toVector(lat: number, lon: number, radius = R): THREE.Vector3 {
  const phi = THREE.MathUtils.degToRad(90 - lat);
  const theta = THREE.MathUtils.degToRad(lon + 180);
  return new THREE.Vector3(-radius * Math.sin(phi) * Math.cos(theta), radius * Math.cos(phi), radius * Math.sin(phi) * Math.sin(theta));
}

/** Pseudoaleatorio deterministico em [0, 1): o brilho de cada ponto nao muda entre renderizacoes. */
const hash01 = (n: number) => {
  const x = Math.sin(n * 12.9898) * 43758.5453;
  return x - Math.floor(x);
};

/** Continentes como nuvem de pontos, com brilho maior na face voltada para a camera. */
function LandDots() {
  const geometry = useMemo(() => {
    const data = landPoints as number[];
    const positions = new Float32Array((data.length / 2) * 3);
    const seeds = new Float32Array(data.length / 2);
    for (let i = 0; i < data.length; i += 2) {
      const v = toVector(data[i] / 10, data[i + 1] / 10, R * 1.002);
      positions.set([v.x, v.y, v.z], (i / 2) * 3);
      seeds[i / 2] = hash01(i);
    }
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    g.setAttribute('seed', new THREE.BufferAttribute(seeds, 1));
    return g;
  }, []);

  const material = useMemo(
    () =>
      new THREE.ShaderMaterial({
        transparent: true,
        depthWrite: false,
        uniforms: { uPixelRatio: { value: Math.min(window.devicePixelRatio, 2) } },
        vertexShader: /* glsl */ `
          attribute float seed;
          uniform float uPixelRatio;
          varying float vFacing;
          varying float vTwinkle;
          void main() {
            vec4 mv = modelViewMatrix * vec4(position, 1.0);
            vec3 n = normalize(normalMatrix * normalize(position));
            vFacing = clamp(dot(n, normalize(-mv.xyz)), 0.0, 1.0);
            // Brilho estavel por ponto (sem cintilar): variacao fixa pela semente.
            vTwinkle = 0.85 + 0.15 * seed;
            // Tamanho minimo de ~2.5px evita serrilhado/piscar ao girar.
            gl_PointSize = max(2.5 * uPixelRatio, (2.6 + seed * 0.8) * uPixelRatio * (3.0 / -mv.z));
            gl_Position = projectionMatrix * mv;
          }`,
        fragmentShader: /* glsl */ `
          varying float vFacing;
          varying float vTwinkle;
          void main() {
            float d = length(gl_PointCoord - 0.5);
            if (d > 0.5) discard;
            vec3 teal = vec3(0.21, 0.88, 0.78);
            vec3 blue = vec3(0.20, 0.55, 0.93);
            vec3 color = mix(blue, teal, vFacing);
            // Some suavemente na borda do globo: sem "acender e apagar" ao girar.
            float limb = smoothstep(0.0, 0.3, vFacing);
            float alpha = smoothstep(0.5, 0.2, d) * (0.2 + 0.8 * pow(vFacing, 1.4)) * vTwinkle * limb;
            gl_FragColor = vec4(color, alpha);
          }`,
      }),
    [],
  );

  return <points geometry={geometry} material={material} />;
}

/** Halo atmosferico (fresnel) ao redor do globo. */
function Atmosphere() {
  const material = useMemo(
    () =>
      new THREE.ShaderMaterial({
        transparent: true,
        side: THREE.BackSide,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        vertexShader: /* glsl */ `
          varying vec3 vNormal;
          varying vec3 vView;
          void main() {
            vec4 mv = modelViewMatrix * vec4(position, 1.0);
            vNormal = normalize(normalMatrix * normal);
            vView = normalize(-mv.xyz);
            gl_Position = projectionMatrix * mv;
          }`,
        fragmentShader: /* glsl */ `
          varying vec3 vNormal;
          varying vec3 vView;
          void main() {
            float rim = pow(1.0 - abs(dot(vNormal, vView)), 2.2);
            gl_FragColor = vec4(vec3(0.2, 0.62, 0.95) * rim * 1.6, rim);
          }`,
      }),
    [],
  );
  return (
    <mesh material={material} scale={1.14}>
      <sphereGeometry args={[R, 64, 64]} />
    </mesh>
  );
}

const TONES: Record<ArcTone, { line: string; packet: [number, number, number]; origin: [number, number, number] }> = {
  hostile: { line: '#ff4d5e', packet: [1, 0.75, 0.78], origin: [1, 0.3, 0.37] },
  live: { line: '#ff7a45', packet: [1, 0.85, 0.6], origin: [1, 0.48, 0.27] },
  legit: { line: '#36e0c8', packet: [0.75, 1, 0.95], origin: [0.21, 0.88, 0.78] },
};

/** Arco animado origem -> destino: tubo com pulso viajando e um "pacote" brilhante. */
function Arc({ arc, index }: { arc: GlobeArc; index: number }) {
  const packet = useRef<THREE.Group>(null);
  const tone = TONES[arc.tone];
  const speed = 0.18 + arc.weight * 0.22;
  const { curve, geometry, material } = useMemo(() => {
    const start = toVector(arc.from.lat, arc.from.lon, R * 1.005);
    const end = toVector(arc.to.lat, arc.to.lon, R * 1.005);
    const distance = start.distanceTo(end);
    const lift = R + distance * 0.42;
    const mid = start.clone().add(end).multiplyScalar(0.5).normalize().multiplyScalar(lift);
    const c1 = start.clone().lerp(mid, 0.66).normalize().multiplyScalar(R + distance * 0.32);
    const c2 = end.clone().lerp(mid, 0.66).normalize().multiplyScalar(R + distance * 0.32);
    const bez = new THREE.CubicBezierCurve3(start, c1, c2, end);
    const mat = new THREE.ShaderMaterial({
      transparent: true,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
      uniforms: { uTime: { value: 0 }, uColor: { value: new THREE.Color(tone.line) }, uOffset: { value: index * 0.37 }, uSpeed: { value: speed } },
      vertexShader: /* glsl */ `
        varying vec2 vUv;
        void main() { vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`,
      fragmentShader: /* glsl */ `
        uniform float uTime;
        uniform vec3 uColor;
        uniform float uOffset;
        uniform float uSpeed;
        varying vec2 vUv;
        void main() {
          float head = fract(uTime * uSpeed + uOffset);
          float trail = smoothstep(head - 0.35, head, vUv.x) * step(vUv.x, head);
          gl_FragColor = vec4(uColor * (0.6 + trail * 1.8), 0.16 + trail * 1.3);
        }`,
    });
    const radius = 0.0028 + arc.weight * 0.0034;
    return { curve: bez, geometry: new THREE.TubeGeometry(bez, 96, radius, 8, false), material: mat };
  }, [arc, index, tone.line, speed]);

  useEffect(
    () => () => {
      geometry.dispose();
      material.dispose();
    },
    [geometry, material],
  );

  useFrame(({ clock }) => {
    material.uniforms.uTime.value = clock.elapsedTime;
    packet.current?.position.copy(curve.getPointAt((clock.elapsedTime * speed + index * 0.37) % 1));
  });

  return (
    <group>
      <mesh geometry={geometry} material={material} />
      <group ref={packet}>
        <mesh>
          <sphereGeometry args={[0.009 + arc.weight * 0.005, 12, 12]} />
          <meshBasicMaterial color={tone.packet} toneMapped={false} />
        </mesh>
        <sprite scale={0.07 + arc.weight * 0.03}>
          <spriteMaterial map={glowTexture()} color={tone.line} transparent depthWrite={false} blending={THREE.AdditiveBlending} opacity={0.9} />
        </sprite>
      </group>
      <mesh position={curve.getPoint(0)}>
        <sphereGeometry args={[0.012 + arc.weight * 0.01, 16, 16]} />
        <meshBasicMaterial color={tone.origin} toneMapped={false} />
      </mesh>
      <sprite position={curve.getPoint(0)} scale={0.06 + arc.weight * 0.05}>
        <spriteMaterial map={glowTexture()} color={tone.line} transparent depthWrite={false} blending={THREE.AdditiveBlending} opacity={0.55} />
      </sprite>
    </group>
  );
}

/** Coluna de luz num pais de origem: altura proporcional ao volume de ataques. */
function Hotspot({ spot }: { spot: GlobeHotspot }) {
  const { position, quaternion } = useMemo(() => {
    const p = toVector(spot.lat, spot.lon, R);
    return { position: p, quaternion: new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(0, 1, 0), p.clone().normalize()) };
  }, [spot.lat, spot.lon]);
  const height = 0.025 + spot.intensity * 0.17;
  // Estatico de proposito: dezenas de aneis pulsando pareciam o globo piscando.
  return (
    <group position={position} quaternion={quaternion}>
      <mesh position={[0, height / 2, 0]}>
        <cylinderGeometry args={[0.0018, 0.0055, height, 10, 1, true]} />
        <meshBasicMaterial color={[1, 0.45 + spot.intensity * 0.35, 0.25]} transparent opacity={0.9} />
      </mesh>
      <sprite position={[0, 0.004, 0]} scale={0.03 + spot.intensity * 0.04}>
        <spriteMaterial map={glowTexture()} color="#ff7a45" transparent depthWrite={false} blending={THREE.AdditiveBlending} opacity={0.6} />
      </sprite>
    </group>
  );
}

/** Anel pulsante na sede (alvo do cenario). */
function HqBeacon() {
  const ring = useRef<THREE.Mesh>(null);
  const position = useMemo(() => toVector(HQ.lat, HQ.lon, R * 1.006), []);
  const quaternion = useMemo(() => new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(0, 0, 1), position.clone().normalize()), [position]);
  useFrame(({ clock }) => {
    if (!ring.current) return;
    const t = (clock.elapsedTime * 0.4) % 1;
    ring.current.scale.setScalar(1 + t * 3.2);
    (ring.current.material as THREE.MeshBasicMaterial).opacity = 1 - t;
  });
  return (
    <group position={position} quaternion={quaternion}>
      <mesh>
        <circleGeometry args={[0.024, 32]} />
        <meshBasicMaterial color="#ffffff" />
      </mesh>
      <mesh ref={ring}>
        <ringGeometry args={[0.03, 0.036, 48]} />
        <meshBasicMaterial color="#36e0c8" transparent side={THREE.DoubleSide} />
      </mesh>
    </group>
  );
}

function Globe({ data, animate, framing }: { data: GlobeData; animate: boolean; framing: 'hero' | 'center' }) {
  const group = useRef<THREE.Group>(null);
  const pointer = useRef({ x: 0, y: 0 });
  const spinAngle = useRef(0);
  // Rotacao feita pelo usuario (arrastar), somada ao movimento automatico, com inercia.
  const drag = useRef({ active: false, id: -1, x: 0, y: 0, yaw: 0, pitch: 0, vYaw: 0, vPitch: 0, touch: false });
  const { size, gl } = useThree();
  const compact = size.width < 760;
  const base = useMemo(() => {
    if (framing === 'center') return { x: 0, y: 0, s: compact ? 0.82 : 1 };
    return compact ? { x: 0, y: 0.62, s: 0.7 } : { x: 1.2, y: 0.05, s: 0.9 };
  }, [compact, framing]);

  useEffect(() => {
    if (!animate) return;
    // O canvas pode ficar atras do texto: o mouse e lido na janela inteira.
    const onMove = (e: PointerEvent) => {
      pointer.current.x = (e.clientX / window.innerWidth) * 2 - 1;
      pointer.current.y = (e.clientY / window.innerHeight) * 2 - 1;
    };
    window.addEventListener('pointermove', onMove, { passive: true });
    return () => window.removeEventListener('pointermove', onMove);
  }, [animate]);

  useEffect(() => {
    const el = gl.domElement;
    // pan-y: no celular, arrastar na horizontal gira o globo e na vertical continua rolando a pagina.
    el.style.touchAction = 'pan-y';
    el.style.cursor = 'grab';
    const d = drag.current;
    const onDown = (e: PointerEvent) => {
      if (e.button !== 0) return;
      d.active = true;
      d.id = e.pointerId;
      d.x = e.clientX;
      d.y = e.clientY;
      d.vYaw = 0;
      d.vPitch = 0;
      d.touch = e.pointerType !== 'mouse';
      el.setPointerCapture(e.pointerId);
      el.style.cursor = 'grabbing';
    };
    const onMove = (e: PointerEvent) => {
      if (!d.active || e.pointerId !== d.id) return;
      const dx = e.clientX - d.x;
      const dy = e.clientY - d.y;
      d.x = e.clientX;
      d.y = e.clientY;
      // Sensibilidade proporcional ao tamanho do canvas: meia largura arrastada ~ meia volta.
      const k = Math.PI / Math.max(320, el.clientWidth);
      d.vYaw = dx * k;
      d.vPitch = d.touch ? 0 : dy * k;
      d.yaw += d.vYaw;
      d.pitch = THREE.MathUtils.clamp(d.pitch + d.vPitch, -1.1, 1.1);
    };
    const onUp = (e: PointerEvent) => {
      if (e.pointerId !== d.id) return;
      d.active = false;
      el.style.cursor = 'grab';
      if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    };
    el.addEventListener('pointerdown', onDown);
    el.addEventListener('pointermove', onMove);
    el.addEventListener('pointerup', onUp);
    el.addEventListener('pointercancel', onUp);
    return () => {
      el.removeEventListener('pointerdown', onDown);
      el.removeEventListener('pointermove', onMove);
      el.removeEventListener('pointerup', onUp);
      el.removeEventListener('pointercancel', onUp);
    };
  }, [gl]);

  useFrame(({ clock }, delta) => {
    const g = group.current;
    if (!g) return;
    const d = drag.current;
    if (!d.active) {
      // Inercia: o globo continua girando um pouco depois de soltar e desacelera.
      const friction = Math.pow(0.9, delta * 60);
      d.vYaw *= friction;
      d.vPitch *= friction;
      d.yaw += d.vYaw;
      d.pitch = THREE.MathUtils.clamp(d.pitch + d.vPitch, -1.1, 1.1);
    }
    const t = animate ? clock.elapsedTime : 0;
    const scroll = animate && framing === 'hero' ? Math.min(1, window.scrollY / window.innerHeight) : 0;
    if (animate && data.spin && !d.active) spinAngle.current += delta * 0.06;
    // Cenario: enquadra America do Sul + Atlantico + Europa. Ao vivo: gira devagar.
    const baseY = data.spin ? THREE.MathUtils.degToRad(-60) - spinAngle.current : THREE.MathUtils.degToRad(-72) + Math.sin(t * 0.12) * 0.3;
    // Enquanto arrasta, o paralaxe do mouse sai de cena para nao brigar com a mao do usuario.
    const parallax = d.active ? 0 : 1;
    const targetY = baseY + d.yaw + pointer.current.x * 0.22 * parallax - scroll * 0.9;
    const targetX = THREE.MathUtils.degToRad(data.spin ? 18 : 8) + d.pitch + pointer.current.y * 0.12 * parallax + scroll * 0.35;
    const follow = d.active ? 14 : 3;
    g.rotation.y = THREE.MathUtils.damp(g.rotation.y, targetY, follow, delta);
    g.rotation.x = THREE.MathUtils.damp(g.rotation.x, targetX, follow, delta);
    g.position.x = THREE.MathUtils.damp(g.position.x, base.x - (compact ? 0 : scroll * 0.6), 4, delta);
    g.position.y = THREE.MathUtils.damp(g.position.y, base.y + scroll * 0.9, 4, delta);
    g.scale.setScalar(THREE.MathUtils.damp(g.scale.x, base.s * (1 - scroll * 0.25), 4, delta));
  });

  return (
    <group ref={group} position={[base.x, base.y, 0]} scale={base.s}>
      <mesh>
        <sphereGeometry args={[R * 0.995, 64, 64]} />
        <meshBasicMaterial color="#050b18" />
      </mesh>
      <LandDots />
      <Atmosphere />
      {data.showHq && <HqBeacon />}
      {data.hotspots.map((spot) => (
        <Hotspot key={spot.id} spot={spot} />
      ))}
      {data.arcs.map((arc, i) => (
        <Arc key={arc.id} arc={arc} index={i} />
      ))}
    </group>
  );
}

export default function GlobeScene({ data, animate, framing = 'hero' }: { data: GlobeData; animate: boolean; framing?: 'hero' | 'center' }) {
  return (
    <Canvas
      camera={{ position: [0, 0, 3.4], fov: 42 }}
      dpr={[1, 1.75]}
      resize={{ debounce: { scroll: 0, resize: 250 } }}
      gl={{ antialias: true, alpha: true, powerPreference: 'high-performance' }}
      frameloop={animate ? 'always' : 'demand'}
      aria-hidden="true"
    >
      <Stars radius={60} depth={40} count={1400} factor={2.4} saturation={0} fade speed={0} />
      <Globe data={data} animate={animate} framing={framing} />
    </Canvas>
  );
}
