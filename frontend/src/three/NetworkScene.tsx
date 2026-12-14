import { OrbitControls } from '@react-three/drei';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { Bloom, EffectComposer } from '@react-three/postprocessing';
import { useLayoutEffect, useMemo, useRef } from 'react';
import * as THREE from 'three';

type Zone = 'internet' | 'edge' | 'dmz' | 'core' | 'lan' | 'bad' | 'siem';

interface Node {
  id: string;
  label: string;
  position: [number, number, number];
  zone: Zone;
}

const ZONE_COLOR: Record<Zone, string> = {
  internet: '#9887ef',
  edge: '#36e0c8',
  dmz: '#e76624',
  core: '#36e0c8',
  lan: '#338ced',
  bad: '#ff4d5e',
  siem: '#0aac23',
};

const ring = (i: number, n: number, radius: number, y: number): [number, number, number] => {
  const a = (i / n) * Math.PI * 2 + Math.PI / 2;
  return [Math.cos(a) * radius, y, Math.sin(a) * radius];
};

const NODES: Node[] = [
  { id: 'inet', label: 'Internet · 203.0.113.66', position: [0, 3.1, 0], zone: 'internet' },
  { id: 'fw', label: 'fw-edge-01 · netfilter', position: [0, 1.75, 0], zone: 'edge' },
  { id: 'vpn', label: 'VPN-GW-01 :443', position: [-2.1, 1.2, -0.6], zone: 'dmz' },
  { id: 'web', label: 'WEB-01 :443', position: [-2.3, 1.2, 0.9], zone: 'dmz' },
  { id: 'jump', label: 'JUMP-RDP-01 :3389', position: [2.2, 1.2, 0.3], zone: 'dmz' },
  { id: 'core', label: 'Core L3 · ACL inter-VLAN', position: [0, 0, 0], zone: 'core' },
  { id: 'v10', label: 'VLAN 10 · Servidores', position: ring(0, 6, 2.6, -1.4), zone: 'lan' },
  { id: 'v20', label: 'VLAN 20 · Atendimento', position: ring(1, 6, 2.6, -1.4), zone: 'lan' },
  { id: 'v30', label: 'VLAN 30 · Financeiro', position: ring(2, 6, 2.6, -1.4), zone: 'lan' },
  { id: 'v40', label: 'VLAN 40 · TI', position: ring(3, 6, 2.6, -1.4), zone: 'lan' },
  { id: 'v99', label: 'VLAN 99 · Quarentena', position: ring(4, 6, 2.6, -1.4), zone: 'bad' },
  { id: 'v200', label: 'Pool VPN 10.10.200.0/24', position: ring(5, 6, 2.6, -1.4), zone: 'lan' },
  { id: 'siem', label: 'Coleta de logs · CoopShield', position: [0, -2.9, 0], zone: 'siem' },
];

const LINKS: Array<[string, string]> = [
  ['inet', 'fw'],
  ['fw', 'vpn'],
  ['fw', 'web'],
  ['fw', 'jump'],
  ['fw', 'core'],
  ['core', 'v10'],
  ['core', 'v20'],
  ['core', 'v30'],
  ['core', 'v40'],
  ['core', 'v99'],
  ['core', 'v200'],
  ['core', 'siem'],
];

/** Caminho do ataque do cenario de exemplo (cada trecho vira um fluxo vermelho). */
const ATTACK: Array<[string, string]> = [
  ['inet', 'fw'],
  ['fw', 'jump'],
  ['fw', 'vpn'],
  ['v99', 'core'],
  ['core', 'v10'],
  ['v200', 'core'],
  ['v10', 'core'],
  ['core', 'fw'],
  ['fw', 'inet'],
];

const byId = Object.fromEntries(NODES.map((n) => [n.id, n]));
const vec = (id: string) => new THREE.Vector3(...byId[id].position);

function Packet({ from, to, color, speed, offset }: { from: string; to: string; color: string; speed: number; offset: number }) {
  const ref = useRef<THREE.Mesh>(null);
  const [a, b] = useMemo(() => [vec(from), vec(to)], [from, to]);
  useFrame(({ clock }) => {
    const t = (clock.elapsedTime * speed + offset) % 1;
    ref.current?.position.lerpVectors(a, b, t);
  });
  return (
    <mesh ref={ref}>
      <sphereGeometry args={[0.05, 12, 12]} />
      <meshBasicMaterial color={color} toneMapped={false} />
    </mesh>
  );
}

const LABEL_DISTANCE_FACTOR = 7;
const labelWorld = new THREE.Vector3();
const labelCamera = new THREE.Vector3();
const labelDirection = new THREE.Vector3();

/**
 * Rotulo HTML preso a um ponto da cena. Faz o mesmo que o <Html> do drei para texto
 * puro (projecao na tela e escala pela distancia), mas sem criar uma segunda raiz
 * React: o <Html> desmonta essa raiz de forma sincrona durante a desmontagem do
 * Canvas e, ao trocar de pagina, o React lancava "removeChild ... not a child".
 */
function NodeLabel({ text, bad }: { text: string; bad: boolean }) {
  const group = useRef<THREE.Group>(null);
  const el = useMemo(() => document.createElement('div'), []);
  const gl = useThree((state) => state.gl);

  useLayoutEffect(() => {
    const target = gl.domElement.parentNode;
    el.style.cssText = 'position:absolute;top:0;left:0;transform-origin:0 0;pointer-events:none;z-index:5;';
    target?.appendChild(el);
    return () => el.remove();
  }, [el, gl]);

  useLayoutEffect(() => {
    el.innerHTML = '';
    const label = document.createElement('div');
    label.className = `node-label${bad ? ' bad' : ''}`;
    label.style.transform = 'translate3d(-50%,-50%,0)';
    label.textContent = text;
    el.appendChild(label);
  }, [el, text, bad]);

  useFrame(({ camera, size }) => {
    if (!group.current) return;
    group.current.getWorldPosition(labelWorld);
    camera.getWorldPosition(labelCamera);
    camera.getWorldDirection(labelDirection);
    const behind = labelDirection.dot(labelWorld.clone().sub(labelCamera)) <= 0;
    el.style.display = behind ? 'none' : 'block';
    if (behind) return;
    const distance = labelWorld.distanceTo(labelCamera);
    const fov = camera instanceof THREE.PerspectiveCamera ? camera.fov : 50;
    const scale = LABEL_DISTANCE_FACTOR / (2 * Math.tan(THREE.MathUtils.degToRad(fov) / 2) * distance);
    const ndc = labelWorld.clone().project(camera);
    const x = ((ndc.x + 1) / 2) * size.width;
    const y = ((1 - ndc.y) / 2) * size.height;
    el.style.transform = `translate3d(${x}px,${y}px,0) scale(${scale})`;
  });

  return <group ref={group} />;
}

function NodeMesh({ node, showLabels }: { node: Node; showLabels: boolean }) {
  const ref = useRef<THREE.Mesh>(null);
  const color = ZONE_COLOR[node.zone];
  useFrame(({ clock }) => {
    if (!ref.current) return;
    ref.current.rotation.y = clock.elapsedTime * 0.5;
    if (node.zone === 'bad') ref.current.scale.setScalar(1 + Math.sin(clock.elapsedTime * 4) * 0.08);
  });
  const geometry =
    node.zone === 'edge' || node.zone === 'core' ? (
      <octahedronGeometry args={[0.28, 0]} />
    ) : node.zone === 'internet' ? (
      <icosahedronGeometry args={[0.32, 1]} />
    ) : (
      <boxGeometry args={[0.36, 0.22, 0.36]} />
    );
  return (
    <group position={node.position}>
      <mesh ref={ref}>
        {geometry}
        <meshStandardMaterial color={color} emissive={color} emissiveIntensity={0.9} metalness={0.3} roughness={0.35} wireframe={node.zone === 'internet'} />
      </mesh>
      {showLabels && <NodeLabel text={node.label} bad={node.zone === 'bad'} />}
    </group>
  );
}

function Links({ showAttack }: { showAttack: boolean }) {
  const geometry = useMemo(() => {
    const points = LINKS.flatMap(([a, b]) => [vec(a), vec(b)]);
    return new THREE.BufferGeometry().setFromPoints(points);
  }, []);
  return (
    <>
      <lineSegments geometry={geometry}>
        <lineBasicMaterial color="#3a5a8c" transparent opacity={0.7} />
      </lineSegments>
      {LINKS.map(([a, b], i) => (
        <Packet key={`ok-${a}-${b}`} from={i % 2 ? a : b} to={i % 2 ? b : a} color="#36e0c8" speed={0.22} offset={i * 0.13} />
      ))}
      {showAttack &&
        ATTACK.map(([a, b], i) => <Packet key={`atk-${a}-${b}-${i}`} from={a} to={b} color="#ff4d5e" speed={0.45} offset={i * 0.21} />)}
    </>
  );
}

export default function NetworkScene({ showAttack, showLabels, animate }: { showAttack: boolean; showLabels: boolean; animate: boolean }) {
  return (
    <Canvas camera={{ position: [7.4, 3.4, 8.6], fov: 42 }} dpr={[1, 1.75]} frameloop={animate ? 'always' : 'demand'}>
      <ambientLight intensity={0.4} />
      <pointLight position={[4, 6, 4]} intensity={30} />
      <gridHelper args={[14, 28, '#1c2a48', '#121c33']} position={[0, -3.4, 0]} />
      {NODES.map((node) => (
        <NodeMesh key={node.id} node={node} showLabels={showLabels} />
      ))}
      <Links showAttack={showAttack} />
      <OrbitControls enablePan={false} minDistance={6} maxDistance={16} autoRotate={animate} autoRotateSpeed={0.6} enableDamping />
      <EffectComposer>
        <Bloom mipmapBlur intensity={0.8} luminanceThreshold={0.3} />
      </EffectComposer>
    </Canvas>
  );
}
