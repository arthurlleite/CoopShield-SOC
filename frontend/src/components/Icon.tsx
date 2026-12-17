import {
  Activity,
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowRightLeft,
  ArrowUpRight,
  Ban,
  Bell,
  Building2,
  Check,
  ChevronDown,
  ChevronsUp,
  Circle,
  CircleAlert,
  CircleCheck,
  CircleDashed,
  CircleDot,
  CirclePlus,
  CircleSlash,
  CircleX,
  Database,
  Diamond,
  Eye,
  FileOutput,
  FileSearch,
  Globe,
  IdCard,
  Inbox,
  Info,
  KeyRound,
  Laptop,
  ListChecks,
  Lock,
  LogIn,
  Menu,
  Moon,
  OctagonAlert,
  Paperclip,
  Pencil,
  Play,
  RotateCcw,
  ScanSearch,
  Search,
  Settings,
  ShieldAlert,
  ShieldCheck,
  ShieldHalf,
  TriangleAlert,
  UserRound,
  UserRoundCog,
  Webhook,
  X,
  type LucideIcon,
} from 'lucide-react';
import type { IconName } from '../lib/icons';

/**
 * Icones da interface (Lucide, SVG). A camada lib/ guarda apenas o nome do icone;
 * a traducao para o componente fica aqui, para que lib/ nao dependa de React.
 */
const ICONS: Record<IconName, LucideIcon> = {
  activity: Activity,
  'arrow-down': ArrowDown,
  'arrow-left': ArrowLeft,
  'arrow-right': ArrowRight,
  'arrow-right-left': ArrowRightLeft,
  'arrow-up-right': ArrowUpRight,
  ban: Ban,
  bell: Bell,
  building: Building2,
  check: Check,
  'chevron-down': ChevronDown,
  'chevrons-up': ChevronsUp,
  circle: Circle,
  'circle-alert': CircleAlert,
  'circle-check': CircleCheck,
  'circle-dashed': CircleDashed,
  'circle-dot': CircleDot,
  'circle-plus': CirclePlus,
  'circle-slash': CircleSlash,
  'circle-x': CircleX,
  database: Database,
  diamond: Diamond,
  eye: Eye,
  'file-output': FileOutput,
  'file-search': FileSearch,
  globe: Globe,
  'id-card': IdCard,
  inbox: Inbox,
  info: Info,
  key: KeyRound,
  laptop: Laptop,
  'list-checks': ListChecks,
  lock: Lock,
  'log-in': LogIn,
  menu: Menu,
  moon: Moon,
  'octagon-alert': OctagonAlert,
  paperclip: Paperclip,
  pencil: Pencil,
  play: Play,
  'rotate-ccw': RotateCcw,
  'scan-search': ScanSearch,
  search: Search,
  settings: Settings,
  'shield-alert': ShieldAlert,
  'shield-check': ShieldCheck,
  'shield-half': ShieldHalf,
  'triangle-alert': TriangleAlert,
  user: UserRound,
  'user-cog': UserRoundCog,
  webhook: Webhook,
  x: X,
};

interface IconProps {
  name: IconName;
  /** Tamanho em px; o padrao acompanha o corpo do texto. */
  size?: number;
  className?: string;
  /** Texto para leitores de tela; sem ele o icone e decorativo (aria-hidden). */
  label?: string;
  /** Preenche a forma com a cor atual (marcadores de legenda). */
  filled?: boolean;
}

export function Icon({ name, size = 14, className, label, filled = false }: IconProps) {
  const Component = ICONS[name];
  return (
    <Component
      size={size}
      strokeWidth={2}
      fill={filled ? 'currentColor' : 'none'}
      className={className ? `icon ${className}` : 'icon'}
      aria-hidden={label ? undefined : true}
      aria-label={label}
      role={label ? 'img' : undefined}
      focusable="false"
    />
  );
}
