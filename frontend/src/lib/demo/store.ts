import { emptyState, type Ctx, type DemoState } from './engine';
import { seedState } from './seed';

/**
 * Estado mutavel do modo demonstracao (o unico lugar com efeitos: relogio, aleatoriedade
 * e sessionStorage). Fica salvo na aba, entao recarregar a pagina nao perde o que o
 * visitante fez; "restaurar" volta ao historico inicial.
 */

const KEY = 'coopshield.demo.v1';

function load(): DemoState {
  try {
    const raw = window.sessionStorage.getItem(KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as DemoState;
      if (parsed.schema === emptyState().schema) return parsed;
    }
  } catch {
    // Armazenamento indisponivel ou corrompido: recomeca do historico inicial.
  }
  return seedState(Date.now());
}

let state: DemoState | null = null;

function persist() {
  try {
    window.sessionStorage.setItem(KEY, JSON.stringify(state));
  } catch {
    // Sem armazenamento (navegacao privada restrita): a demonstracao segue so em memoria.
  }
}

export function demoState(): DemoState {
  state ??= load();
  return state;
}

export const demoCtx = (): Ctx => ({ now: Date.now(), random: Math.random });

/** Aplica uma operacao do motor e persiste o novo estado. */
export function updateDemo<R>(operation: (current: DemoState, ctx: Ctx) => { state: DemoState } & R): Omit<{ state: DemoState } & R, 'state'> {
  const { state: next, ...result } = operation(demoState(), demoCtx());
  state = next;
  persist();
  return result;
}

export function resetDemo() {
  state = seedState(Date.now());
  persist();
}
