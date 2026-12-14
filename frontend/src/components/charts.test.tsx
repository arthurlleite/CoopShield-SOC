import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { BarList } from './charts';

const data = [
  { key: '203.0.113.66', value: 1200, note: 'origem externa' },
  { key: '198.51.100.7', value: 300 },
];

describe('BarList', () => {
  it('renderiza uma linha por item com rotulo e valor formatado em pt-BR', () => {
    const { container } = render(<BarList data={data} />);
    const rows = container.querySelectorAll('.bar-row');
    expect(rows).toHaveLength(2);
    expect(screen.getByText('203.0.113.66')).toHaveAttribute('title', '203.0.113.66');
    expect(screen.getByText('1.200')).toHaveClass('bar-value');
    expect(screen.getByText('300')).toHaveClass('bar-value');
  });

  it('dimensiona as barras pelo maior valor, com largura minima visivel', () => {
    const { container } = render(<BarList data={[...data, { key: 'zero', value: 0 }]} color="red" />);
    const widths = [...container.querySelectorAll<HTMLElement>('.bar-fill')].map((el) => el.style.width);
    expect(widths).toEqual(['100%', '25%', '1.5%']);
    expect(container.querySelector<HTMLElement>('.bar-fill')!.style.background).toBe('red');
  });

  it('aceita formatador e maximo externos', () => {
    const { container } = render(<BarList data={data} max={2400} format={(v) => `${v} conexoes`} />);
    expect(screen.getByText('1200 conexoes')).toBeInTheDocument();
    expect(container.querySelector<HTMLElement>('.bar-fill')!.style.width).toBe('50%');
  });

  it('mostra o detalhe do item no tooltip ao passar o mouse', () => {
    const { container } = render(<BarList data={data} />);
    const first = container.querySelector('.bar-row')!;
    fireEvent.mouseMove(first, { clientX: 10, clientY: 10 });
    expect(screen.getByText('origem externa')).toBeInTheDocument();
    fireEvent.mouseLeave(first);
    expect(screen.queryByText('origem externa')).not.toBeInTheDocument();
  });
});
