import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { KriBadge, LevelBadge } from './ui';

describe('LevelBadge', () => {
  it('mostra rotulo e icone do nivel, com a pontuacao quando informada', () => {
    const { container } = render(<LevelBadge level="CRITICAL" score={20} />);
    const badge = container.querySelector('.level') as HTMLElement;
    expect(badge).toHaveTextContent('Crítico');
    expect(badge).toHaveTextContent('· 20');
    expect(badge.style.getPropertyValue('--level-color')).toBe('var(--status-critical)');
    // O icone e decorativo: leitores de tela leem so o rotulo.
    expect(badge.querySelector('.level-icon')).toHaveAttribute('aria-hidden', 'true');
  });

  it('omite a pontuacao quando ausente', () => {
    render(<LevelBadge level="LOW" />);
    expect(screen.getByText('Baixo')).not.toHaveTextContent('·');
  });
});

describe('KriBadge', () => {
  it.each([
    ['RED', 'Vermelho', 'lucide-circle-x'],
    ['AMBER', 'Âmbar', 'lucide-triangle-alert'],
    ['GREEN', 'Verde', 'lucide-circle-check'],
  ] as const)('status %s tem rotulo e icone proprios', (status, label, icon) => {
    const { container } = render(<KriBadge status={status} />);
    expect(container).toHaveTextContent(label);
    expect(container.querySelector(`.level-icon svg.${icon}`)).not.toBeNull();
  });
});
