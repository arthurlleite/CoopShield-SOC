import { Stars } from '@react-three/drei';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { Bloom, EffectComposer } from '@react-three/postprocessing';
import { useEffect, useMemo, useRef } from 'react';
import * as THREE from 'three';
import landPoints from '../data/land-points.json';
import { HQ, type GeoOrigin } from '../lib/geo';

const R = 1;

function toVector(lat: number, lon: number, radius = R): THREE.Vector3 {
  const phi = THREE.MathUtils.degToRad(90 - lat);
  const theta = THREE.MathUtils.degToRad(lon + 180);
  return new THREE.Vector3(-radius * Math.sin(phi) * Math.cos(theta), radius * Math.cos(phi), radius * Math.sin(phi) * Math.sin(theta));
}

/** Continentes como nuvem de pontos, com brilho maior na face voltada para a camera. */
function LandDots() {
  const geometry = useMemo(() => {
    const data = landPoints as number[];
    const positions = new Float32Array((data.length / 2) * 3);
    const seeds = new Float32Array(data.length / 2);
    for (let i = 0; i < data.length; i += 2) {
      const v = toVector(data[i] / 10, data[i + 1] / 10, R * 1.002);
      positions.set([v.x, v.y, v.z], (i / 2) * 3);
      seeds[i / 2] = Math.random();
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
        uniforms: { uTime: { value: 0 }, uPixelRatio: { value: Math.min(window.devicePixelRatio, 2) } },
        vertexShader: /* glsl */ `
          attribute float seed;
          uniform float uTime;
          uniform float uPixelRatio;
          varying float vFacing;
          varying float vTwinkle;
          void main() {
            vec4 mv = modelViewMatrix * vec4(position, 1.0);
            vec3 n = normalize(normalMatrix * normalize(position));
            vFacing = clamp(dot(n, normalize(-mv.xyz)), 0.0, 1.0);
            vTwinkle = 0.75 + 0.25 * sin(uTime * 1.6 + seed * 40.0);
            gl_PointSize = (2.2 + seed * 1.2) * uPixelRatio * (3.0 / -mv.z);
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
            float alpha = smoothstep(0.5, 0.15, d) * (0.15 + 0.85 * pow(vFacing, 1.4)) * vTwinkle;
            gl_FragColor = vec4(color, alpha);
          }`,
      }),
    [],
  );

  useFrame(({ clock }) => {
    material.uniforms.uTime.value = clock.elapsedTime;
  });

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

/** Arco animado de uma origem ate a sede: tubo com pulso viajando e um "pacote". */
function Arc({ origin, index }: { origin: GeoOrigin; index: number }) {
  const packet = useRef<THREE.Mesh>(null);
  const { curve, geometry, material } = useMemo(() => {
    const start = toVector(origin.lat, origin.lon, R * 1.005);
    const end = toVector(HQ.lat, HQ.lon, R * 1.005);
    const distance = start.distanceTo(end);
    const mid = start.clone().add(end).multiplyScalar(0.5).normalize().multiplyScalar(R + distance * 0.42);
    const c1 = start.clone().lerp(mid, 0.66).normalize().multiplyScalar(R + distance * 0.32);
    const c2 = end.clone().lerp(mid, 0.66).normalize().multiplyScalar(R + distance * 0.32);
    const bez = new THREE.CubicBezierCurve3(start, c1, c2, end);
    const color = new THREE.Color(origin.hostile ? '#ff4d5e' : '#36e0c8');
    const mat = new THREE.ShaderMaterial({
      transparent: true,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
      uniforms: { uTime: { value: 0 }, uColor: { value: color }, uOffset: { value: index * 0.37 } },
      vertexShader: /* glsl */ `
        varying vec2 vUv;
        void main() { vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`,
      fragmentShader: /* glsl */ `
        uniform float uTime;
        uniform vec3 uColor;
        uniform float uOffset;
        varying vec2 vUv;
        void main() {
          float head = fract(uTime * 0.28 + uOffset);
          float trail = smoothstep(head - 0.35, head, vUv.x) * step(vUv.x, head);
          float base = 0.18;
          float a = base + trail * 1.4;
          gl_FragColor = vec4(uColor * (0.6 + trail * 1.8), a);
        }`,
    });
    return { curve: bez, geometry: new THREE.TubeGeometry(bez, 96, 0.0042, 8, false), material: mat };
  }, [origin, index]);

  useFrame(({ clock }) => {
    material.uniforms.uTime.value = clock.elapsedTime;
    const head = (clock.elapsedTime * 0.28 + index * 0.37) % 1;
    packet.current?.position.copy(curve.getPointAt(head));
  });

  const start = curve.getPoint(0);
  return (
    <group>
      <mesh geometry={geometry} material={material} />
      <mesh ref={packet}>
        <sphereGeometry args={[0.014, 12, 12]} />
        <meshBasicMaterial color={origin.hostile ? '#ff8a94' : '#9ff5e8'} toneMapped={false} />
      </mesh>
      <mesh position={start}>
        <sphereGeometry args={[origin.hostile ? 0.022 : 0.016, 16, 16]} />
        <meshBasicMaterial color={origin.hostile ? '#ff4d5e' : '#36e0c8'} toneMapped={false} />
      </mesh>
    </group>
  );
}

/** Anel pulsante na sede (alvo). */
function HqBeacon() {
  const ring = useRef<THREE.Mesh>(null);
  const position = useMemo(() => toVector(HQ.lat, HQ.lon, R * 1.006), []);
  const quaternion = useMemo(() => new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(0, 0, 1), position.clone().normalize()), [position]);
  useFrame(({ clock }) => {
    if (!ring.current) return;
    const t = (clock.elapsedTime * 0.7) % 1;
    ring.current.scale.setScalar(1 + t * 3.2);
    (ring.current.material as THREE.MeshBasicMaterial).opacity = 1 - t;
  });
  return (
    <group position={position} quaternion={quaternion}>
      <mesh>
        <circleGeometry args={[0.024, 32]} />
        <meshBasicMaterial color="#ffffff" toneMapped={false} />
      </mesh>
      <mesh ref={ring}>
        <ringGeometry args={[0.03, 0.036, 48]} />
        <meshBasicMaterial color="#36e0c8" transparent toneMapped={false} side={THREE.DoubleSide} />
      </mesh>
    </group>
  );
}

function Globe({ origins, animate }: { origins: GeoOrigin[]; animate: boolean }) {
  const group = useRef<THREE.Group>(null);
  const pointer = useRef({ x: 0, y: 0 });
  const { size } = useThree();
  const compact = size.width < 760;
  const base = useMemo(() => (compact ? { x: 0, y: 0.62, s: 0.7 } : { x: 1.2, y: 0.05, s: 0.9 }), [compact]);

  useEffect(() => {
    if (!animate) return;
    // O canvas fica atras do texto: o mouse e lido na janela inteira.
    const onMove = (e: PointerEvent) => {
      pointer.current.x = (e.clientX / window.innerWidth) * 2 - 1;
      pointer.current.y = (e.clientY / window.innerHeight) * 2 - 1;
    };
    window.addEventListener("pointermove", onMove, { passive: true });
    return () => window.removeEventListener("pointermove", onMove);
  }, [animate]);

  useFrame(({ clock }, delta) => {
    const g = group.current;
    if (!g) return;
    const t = animate ? clock.elapsedTime : 0;
    // Progresso da rolagem dentro do hero (0 = topo, 1 = uma tela abaixo).
    const scroll = animate ? Math.min(1, window.scrollY / window.innerHeight) : 0;
    // Enquadra America do Sul + Atlantico + Europa; balanco lento, paralaxe do mouse
    // e, ao rolar, o globo gira para a Europa, sobe e se afasta.
    const targetY = THREE.MathUtils.degToRad(-72) + Math.sin(t * 0.12) * 0.3 + pointer.current.x * 0.22 - scroll * 0.9;
    const targetX = THREE.MathUtils.degToRad(8) + pointer.current.y * 0.12 + scroll * 0.35;
    g.rotation.y = THREE.MathUtils.damp(g.rotation.y, targetY, 3, delta);
    g.rotation.x = THREE.MathUtils.damp(g.rotation.x, targetX, 3, delta);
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
      <HqBeacon />
      {origins.map((origin, i) => (
        <Arc key={origin.key} origin={origin} index={i} />
      ))}
    </group>
  );
}

export default function GlobeScene({ origins, animate }: { origins: GeoOrigin[]; animate: boolean }) {
  return (
    <Canvas
      camera={{ position: [0, 0, 3.4], fov: 42 }}
      dpr={[1, 1.75]}
      gl={{ antialias: true, alpha: true, powerPreference: 'high-performance' }}
      frameloop={animate ? 'always' : 'demand'}
      aria-hidden="true"
    >
      <Stars radius={60} depth={40} count={1800} factor={2.2} saturation={0} fade speed={animate ? 0.4 : 0} />
      <Globe origins={origins} animate={animate} />
      <EffectComposer>
        <Bloom mipmapBlur intensity={0.9} luminanceThreshold={0.25} luminanceSmoothing={0.3} />
      </EffectComposer>
    </Canvas>
  );
}
