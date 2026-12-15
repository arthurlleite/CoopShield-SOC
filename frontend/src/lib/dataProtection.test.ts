import { describe, expect, it } from 'vitest';
import type { SensitiveDataType } from './api/types';
import {
  byFieldName,
  byValue,
  canonicalize,
  classifyFields,
  demoToken,
  detectField,
  isToken,
  isValidCnpj,
  isValidCpf,
  isValidJustification,
  mask,
  normalizedFieldName,
  parseFieldLines,
  passesLuhn,
  tokenCode,
  tokenType,
  typeClassification,
} from './dataProtection';

// CPF/CNPJ de teste: os mesmos valores de exemplo dos testes de backend/dataprotection,
// usados so para exercitar os digitos verificadores. A demonstracao nunca gera CPF.
const TEST_CPF = '529.982.247-25';
const TEST_CNPJ = '11.222.333/0001-81';

describe('validadores', () => {
  it('CPF e CNPJ pelos digitos verificadores', () => {
    expect(isValidCpf(TEST_CPF)).toBe(true);
    expect(isValidCpf('529.982.247-24')).toBe(false);
    expect(isValidCpf('111.111.111-11')).toBe(false);
    expect(isValidCpf('123')).toBe(false);
    expect(isValidCnpj(TEST_CNPJ)).toBe(true);
    expect(isValidCnpj('11.222.333/0001-80')).toBe(false);
    expect(isValidCnpj('00.000.000/0000-00')).toBe(false);
    expect(isValidCnpj('12')).toBe(false);
  });

  it('Luhn do cartao de teste documentado', () => {
    expect(passesLuhn('4111 1111 1111 1111')).toBe(true);
    expect(passesLuhn('4111 1111 1111 1112')).toBe(false);
    expect(passesLuhn('5')).toBe(false);
  });

  it('justificativa de 20 a 500 caracteres apos trim', () => {
    expect(isValidJustification('curta')).toBe(false);
    expect(isValidJustification(`   ${'a'.repeat(20)}   `)).toBe(true);
    expect(isValidJustification('a'.repeat(501))).toBe(false);
  });
});

describe('tokens', () => {
  it('reconhece o formato tok_<tipo>_<32>', () => {
    const token = demoToken('EMAIL', 'Cliente@Example.com');
    expect(token).toMatch(/^tok_email_[A-Za-z0-9_-]{32}$/);
    expect(tokenType(token)).toBe('EMAIL');
    expect(isToken(token)).toBe(true);
    expect(tokenType('tok_zzz_' + 'a'.repeat(32))).toBeNull();
    expect(tokenType('tok_email_curto')).toBeNull();
    expect(tokenType(null)).toBeNull();
    expect(tokenType(undefined)).toBeNull();
  });

  it('e deterministico pela forma canonica', () => {
    expect(demoToken('EMAIL', 'Cliente@Example.com')).toBe(demoToken('EMAIL', ' cliente@example.com '));
    expect(demoToken('PAYMENT_CARD', '4111 1111 1111 1111')).toBe(demoToken('PAYMENT_CARD', '4111111111111111'));
    expect(demoToken('EMAIL', 'a@example.com')).not.toBe(demoToken('EMAIL', 'b@example.com'));
  });

  it('canoniza cada tipo como o backend', () => {
    const cases: [SensitiveDataType, string, string][] = [
      ['CPF', '529.982.247-25', '52998224725'],
      ['PHONE', '(11) 5555-0123', '1155550123'],
      ['EMAIL', ' A@B.COM ', 'a@b.com'],
      ['PERSON_NAME', ' Maria   da  Silva ', 'maria da silva'],
      ['BANK_ACCOUNT', '12.345-6', '123456'],
      ['BANK_BRANCH', '0001-x', '0001X'],
      ['PIX_KEY', 'ABC', 'abc'],
      ['IP_ADDRESS', '203.0.113.1', '203.0.113.1'],
      ['CNPJ', TEST_CNPJ, '11222333000181'],
      ['PAYMENT_CARD', '4111-1111', '41111111'],
    ];
    for (const [type, value, expected] of cases) expect(canonicalize(type, value)).toBe(expected);
    expect(tokenCode('BANK_BRANCH')).toBe('agency');
    expect(typeClassification('PIX_KEY')).toBe('RESTRICTED');
  });
});

describe('mascaramento (DataMasker)', () => {
  it.each([
    ['CPF', TEST_CPF, '***.982.247-**'],
    ['CPF', '123', '****'],
    ['CNPJ', TEST_CNPJ, '**.***.333/0001-**'],
    ['CNPJ', 'invalido-longo', '************go'],
    ['EMAIL', 'Ana.Souza@Example.COM', 'A***@E***.com'],
    ['EMAIL', 'semarroba', '*******ba'],
    ['PHONE', '(11) 5555-0123', '(**) *****-0123'],
    ['PHONE', '123', '****'],
    ['PAYMENT_CARD', '4111 1111 1111 1111', '**** **** **** 1111'],
    ['PAYMENT_CARD', '41111', '****'],
    ['BANK_ACCOUNT', '12345-6', '****56'],
    ['BANK_ACCOUNT', '123', '****'],
    ['BANK_BRANCH', '0001', '***1'],
    ['PIX_KEY', 'chave@example.com', 'c***@e***.com'],
    ['PIX_KEY', TEST_CPF, '***.982.247-**'],
    ['PIX_KEY', '+55 11 95555-0123', '(**) *****-0123'],
    ['PIX_KEY', 'aleatoria-0f3c9a', '************9a'],
    ['PERSON_NAME', 'Cliente Sintético Exemplo', 'C*** S*** E***'],
    ['IP_ADDRESS', '203.0.113.42', '203.***.***.***'],
    ['IP_ADDRESS', '2001:db8::1', '*********:1'],
  ] as [SensitiveDataType, string, string][])('%s %s', (type, value, expected) => {
    expect(mask(type, value)).toBe(expected);
  });

  it('valor vazio vira mascara total', () => {
    expect(mask('EMAIL', '')).toBe('****');
    expect(mask('EMAIL', null)).toBe('****');
  });
});

describe('classificador (SensitiveDataClassifier)', () => {
  it('nome do campo tem precedencia sobre o valor', () => {
    expect(normalizedFieldName('metadata.Customer_Email')).toBe('customeremail');
    const byName: [string, SensitiveDataType][] = [
      ['nomeCliente', 'PERSON_NAME'],
      ['sourceIp', 'IP_ADDRESS'],
      ['cpfTitular', 'CPF'],
      ['cnpjEmpresa', 'CNPJ'],
      ['chavePix', 'PIX_KEY'],
      ['mail', 'EMAIL'],
      ['celular', 'PHONE'],
      ['mobile', 'PHONE'],
      ['fone', 'PHONE'],
      ['cartao', 'PAYMENT_CARD'],
      ['creditCardNumber', 'PAYMENT_CARD'],
      ['conta', 'BANK_ACCOUNT'],
      ['numeroConta', 'BANK_ACCOUNT'],
      ['agencia', 'BANK_BRANCH'],
    ];
    for (const [name, type] of byName) expect(byFieldName(normalizedFieldName(name))).toBe(type);
    expect(byFieldName('')).toBeNull();
    expect(byFieldName('recordcount')).toBeNull();
  });

  it('formato do valor quando o nome nao diz nada', () => {
    expect(byValue('x@example.org')).toBe('EMAIL');
    expect(byValue(TEST_CPF)).toBe('CPF');
    expect(byValue(TEST_CNPJ)).toBe('CNPJ');
    expect(byValue('4111 1111 1111 1111')).toBe('PAYMENT_CARD');
    expect(byValue('(11) 5555-0123')).toBe('PHONE');
    expect(byValue('203.0.113.9')).toBe('IP_ADDRESS');
    expect(byValue('5000')).toBeNull();
  });

  it('ignora tokens, vazios e campos comuns', () => {
    expect(detectField('email', demoToken('EMAIL', 'a@example.com'))).toBeNull();
    expect(detectField('email', '  ')).toBeNull();
    expect(detectField('', 'x@example.com')).toBeNull();
    expect(detectField('a', null)).toBeNull();
    expect(detectField('contato', 'x@example.com')).toMatchObject({ detectedBy: 'VALUE_PATTERN', rule: 'value-pattern:email' });
    expect(detectField('metadata.cardNumber', 'nao-numero')).toMatchObject({ detectedBy: 'FIELD_NAME', rule: 'field-name:card', classification: 'RESTRICTED' });
  });

  it('nivel do evento e o maior entre os campos (piso INTERNAL)', () => {
    expect(classifyFields({ recordCount: '5000' })).toEqual({ dataClassification: 'INTERNAL', sensitiveFields: [] });
    expect(classifyFields({ ip: '203.0.113.1', email: 'a@example.com' }).dataClassification).toBe('SENSITIVE');
    const restricted = classifyFields({ email: 'a@example.com', cardNumber: '4111111111111111', ip: '203.0.113.1' });
    expect(restricted.dataClassification).toBe('RESTRICTED');
    expect(restricted.sensitiveFields.map((f) => f.maskedValue)).toEqual(['a***@e***.com', '**** **** **** 1111', '203.***.***.***']);
  });

  it('le campos "caminho: valor" por linha', () => {
    expect(parseFieldLines('a: 1\r\nsem dois pontos\n: vazio\nip: 2001:db8::1\n b : x ')).toEqual({ a: '1', ip: '2001:db8::1', b: 'x' });
  });
});
