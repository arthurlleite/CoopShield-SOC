import type { ClassifiedField, ClassifyResponse, DataClassification, SensitiveDataType } from './api/types';

/**
 * Espelho fiel, em TypeScript puro, do classificador, do mascaramento e do formato de
 * token do modulo backend/dataprotection (SensitiveDataClassifier, DataMasker,
 * TokenFormat). Usado no modo demonstracao; no modo ao vivo quem classifica e a API.
 */

const TYPE_META: Record<SensitiveDataType, { code: string; classification: DataClassification }> = {
  CPF: { code: 'cpf', classification: 'RESTRICTED' },
  CNPJ: { code: 'cnpj', classification: 'SENSITIVE' },
  EMAIL: { code: 'email', classification: 'SENSITIVE' },
  PHONE: { code: 'phone', classification: 'SENSITIVE' },
  PAYMENT_CARD: { code: 'card', classification: 'RESTRICTED' },
  BANK_ACCOUNT: { code: 'acct', classification: 'RESTRICTED' },
  BANK_BRANCH: { code: 'agency', classification: 'SENSITIVE' },
  PIX_KEY: { code: 'pix', classification: 'RESTRICTED' },
  PERSON_NAME: { code: 'name', classification: 'SENSITIVE' },
  IP_ADDRESS: { code: 'ip', classification: 'INTERNAL' },
};

export const tokenCode = (type: SensitiveDataType) => TYPE_META[type].code;
export const typeClassification = (type: SensitiveDataType) => TYPE_META[type].classification;

// ---------- validadores (DocumentValidators) ----------

export function isValidCpf(value: string): boolean {
  const d = value.replace(/\D/g, '');
  if (d.length !== 11 || /^(\d)\1{10}$/.test(d)) return false;
  const digit = (len: number) => {
    let sum = 0;
    for (let i = 0; i < len; i++) sum += Number(d[i]) * (len + 1 - i);
    const r = (sum * 10) % 11;
    return r === 10 ? 0 : r;
  };
  return digit(9) === Number(d[9]) && digit(10) === Number(d[10]);
}

export function isValidCnpj(value: string): boolean {
  const d = value.replace(/\D/g, '');
  if (d.length !== 14 || /^(\d)\1{13}$/.test(d)) return false;
  const digit = (len: number) => {
    const weights = len === 12 ? [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2] : [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
    const sum = weights.reduce((acc, w, i) => acc + w * Number(d[i]), 0);
    const r = sum % 11;
    return r < 2 ? 0 : 11 - r;
  };
  return digit(12) === Number(d[12]) && digit(13) === Number(d[13]);
}

export function passesLuhn(value: string): boolean {
  const d = value.replace(/\D/g, '');
  if (d.length < 2) return false;
  let sum = 0;
  for (let i = 0; i < d.length; i++) {
    let n = Number(d[d.length - 1 - i]);
    if (i % 2 === 1) {
      n *= 2;
      if (n > 9) n -= 9;
    }
    sum += n;
  }
  return sum % 10 === 0;
}

// ---------- formato de token (TokenFormat) ----------

const TOKEN_RE = /^tok_([a-z]{2,8})_([A-Za-z0-9_-]{32})$/;

export function tokenType(value: string | null | undefined): SensitiveDataType | null {
  const match = value ? TOKEN_RE.exec(value) : null;
  if (!match) return null;
  const entry = (Object.entries(TYPE_META) as [SensitiveDataType, { code: string }][]).find(([, meta]) => meta.code === match[1]);
  return entry ? entry[0] : null;
}

export const isToken = (value: string | null | undefined) => tokenType(value) !== null;

/** Forma canonica (valores equivalentes geram o mesmo token). */
export function canonicalize(type: SensitiveDataType, value: string): string {
  const trimmed = value.trim();
  switch (type) {
    case 'CPF':
    case 'CNPJ':
    case 'PAYMENT_CARD':
    case 'PHONE':
      return trimmed.replace(/\D/g, '');
    case 'EMAIL':
      return trimmed.toLowerCase();
    case 'PERSON_NAME':
      return trimmed.replace(/\s+/g, ' ').toLowerCase();
    case 'BANK_ACCOUNT':
    case 'BANK_BRANCH':
      return trimmed.replace(/[\s.-]/g, '').toUpperCase();
    case 'PIX_KEY':
    case 'IP_ADDRESS':
      return trimmed.toLowerCase();
  }
}

const B64URL = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_';

/**
 * Token deterministico de demonstracao (tok_<tipo>_<32 base64url>). O backend usa
 * HMAC-SHA256 com chave secreta; aqui, sem segredo no navegador, um hash nao
 * criptografico basta: os valores sao sinteticos e o cofre da demonstracao e local.
 */
export function demoToken(type: SensitiveDataType, value: string): string {
  const input = `${type}:${canonicalize(type, value)}`;
  let h1 = 0x811c9dc5;
  let h2 = 0x9e3779b9;
  let body = '';
  for (let round = 0; body.length < 32; round++) {
    for (let i = 0; i < input.length; i++) {
      const c = input.charCodeAt(i) + round;
      h1 = Math.imul(h1 ^ c, 0x01000193) >>> 0;
      h2 = Math.imul(h2 ^ (c + h1), 0x85ebca6b) >>> 0;
    }
    let mix = (h1 ^ (h2 >>> 7)) >>> 0;
    for (let k = 0; k < 5 && body.length < 32; k++) {
      body += B64URL[mix & 63];
      mix = (mix >>> 6) | ((h2 & 63) << 26);
      h2 = Math.imul(h2 ^ mix, 0xc2b2ae35) >>> 0;
    }
  }
  return `tok_${tokenCode(type)}_${body}`;
}

// ---------- mascaramento (DataMasker) ----------

const FULL_MASK = '****';

function generic(value: string): string {
  if (value.length <= 6) return FULL_MASK;
  return '*'.repeat(Math.min(value.length - 2, 12)) + value.slice(-2);
}

function maskEmail(value: string): string {
  const at = value.indexOf('@');
  const lastDot = value.lastIndexOf('.');
  if (at < 1 || lastDot <= at + 1 || lastDot === value.length - 1) return generic(value);
  return `${value[0]}***@${value[at + 1]}***${value.slice(lastDot).toLowerCase()}`;
}

function maskCpf(value: string): string {
  const d = value.replace(/\D/g, '');
  return d.length === 11 ? `***.${d.slice(3, 6)}.${d.slice(6, 9)}-**` : generic(value);
}

function maskPhone(value: string): string {
  const d = value.replace(/\D/g, '');
  return d.length < 8 ? generic(value) : `(**) *****-${d.slice(-4)}`;
}

function keepLast(value: string, visible: number): string {
  const compact = value.replace(/[^A-Za-z0-9]/g, '');
  if (compact.length <= visible + 2) return FULL_MASK;
  return '*'.repeat(compact.length - visible) + compact.slice(-visible);
}

export function mask(type: SensitiveDataType, raw: string | null | undefined): string {
  if (raw == null || raw.trim() === '') return FULL_MASK;
  const value = raw.trim();
  switch (type) {
    case 'CPF':
      return maskCpf(value);
    case 'CNPJ': {
      const d = value.replace(/\D/g, '');
      return d.length === 14 ? `**.***.${d.slice(5, 8)}/${d.slice(8, 12)}-**` : generic(value);
    }
    case 'EMAIL':
      return maskEmail(value);
    case 'PHONE':
      return maskPhone(value);
    case 'PAYMENT_CARD': {
      const d = value.replace(/\D/g, '');
      return d.length < 13 ? generic(value) : `**** **** **** ${d.slice(-4)}`;
    }
    case 'BANK_ACCOUNT':
      return keepLast(value, 2);
    case 'BANK_BRANCH':
      return keepLast(value, 1);
    case 'PIX_KEY': {
      if (value.includes('@')) return maskEmail(value);
      const d = value.replace(/\D/g, '');
      if (d.length === 11 && isValidCpf(d) && !value.startsWith('+')) return maskCpf(value);
      if (value.startsWith('+') || value.startsWith('(')) return maskPhone(value);
      return generic(value);
    }
    case 'PERSON_NAME':
      return value
        .split(/\s+/)
        .map((part) => `${part[0]}***`)
        .join(' ');
    case 'IP_ADDRESS':
      return /^\d{1,3}(\.\d{1,3}){3}$/.test(value) ? `${value.slice(0, value.indexOf('.'))}.***.***.***` : generic(value);
  }
}

// ---------- classificador (SensitiveDataClassifier) ----------

const EMAIL = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/;
const CPF = /^\d{3}\.?\d{3}\.?\d{3}-?\d{2}$/;
const CNPJ = /^\d{2}\.?\d{3}\.?\d{3}\/?\d{4}-?\d{2}$/;
const CARD = /^\d(?:[ -]?\d){12,18}$/;
const PHONE = /^(?:\+55\s?)?\(\d{2}\)\s?9?\d{4}-?\d{4}$|^\+55\s?\d{2}\s?9?\d{4}-?\d{4}$/;
const IPV4 = /^((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)$/;

const PERSON_NAME_FIELDS = new Set([
  'name', 'nome', 'fullname', 'nomecompleto', 'firstname', 'lastname', 'surname', 'sobrenome', 'displayname',
  'customername', 'clientname', 'membername', 'holdername', 'cardholder', 'cardholdername', 'titular', 'nometitular',
  'nomecliente', 'nomecooperado', 'cooperadonome', 'cooperadoname', 'socialname', 'nomesocial', 'mothername', 'nomemae',
]);
const IP_FIELDS = new Set(['ip', 'ipaddress', 'sourceip', 'srcip', 'clientip', 'remoteip', 'destinationip', 'dstip', 'ipv4', 'ipv6', 'enderecoip']);
const CARD_EXACT = new Set(['pan', 'card', 'cartao']);
const ACCOUNT_EXACT = new Set(['conta', 'account', 'accountno', 'acct']);

export function normalizedFieldName(path: string): string {
  return path.slice(path.lastIndexOf('.') + 1).toLowerCase().replace(/[^a-z0-9]/g, '');
}

export function byFieldName(name: string): SensitiveDataType | null {
  if (!name) return null;
  if (PERSON_NAME_FIELDS.has(name)) return 'PERSON_NAME';
  if (IP_FIELDS.has(name)) return 'IP_ADDRESS';
  if (name.includes('cpf')) return 'CPF';
  if (name.includes('cnpj')) return 'CNPJ';
  if (name.includes('pix')) return 'PIX_KEY';
  if (name.includes('email') || name === 'mail') return 'EMAIL';
  if (['phone', 'telefone', 'celular', 'whatsapp'].some((t) => name.includes(t)) || name === 'fone' || name === 'mobile') return 'PHONE';
  if (['cardnumber', 'creditcard', 'debitcard', 'numerocartao'].some((t) => name.includes(t)) || CARD_EXACT.has(name)) return 'PAYMENT_CARD';
  if (['accountnumber', 'bankaccount', 'numeroconta', 'contacorrente'].some((t) => name.includes(t)) || ACCOUNT_EXACT.has(name)) return 'BANK_ACCOUNT';
  if (['agencia', 'agency', 'branchcode', 'branchnumber'].some((t) => name.includes(t))) return 'BANK_BRANCH';
  return null;
}

export function byValue(value: string): SensitiveDataType | null {
  if (EMAIL.test(value)) return 'EMAIL';
  if (CPF.test(value) && isValidCpf(value)) return 'CPF';
  if (CNPJ.test(value) && isValidCnpj(value)) return 'CNPJ';
  if (CARD.test(value) && passesLuhn(value)) return 'PAYMENT_CARD';
  if (PHONE.test(value)) return 'PHONE';
  if (IPV4.test(value)) return 'IP_ADDRESS';
  return null;
}

export function detectField(path: string, value: string | null | undefined): ClassifiedField | null {
  if (!path || value == null || value.trim() === '' || isToken(value.trim())) return null;
  const named = byFieldName(normalizedFieldName(path));
  const type = named ?? byValue(value.trim());
  if (!type) return null;
  return {
    path,
    type,
    detectedBy: named ? 'FIELD_NAME' : 'VALUE_PATTERN',
    rule: `${named ? 'field-name' : 'value-pattern'}:${tokenCode(type)}`,
    classification: typeClassification(type),
    maskedValue: mask(type, value),
  };
}

const LEVEL_ORDER: DataClassification[] = ['PUBLIC', 'INTERNAL', 'SENSITIVE', 'RESTRICTED'];

/** Equivale a POST /api/v1/data-protection/classify. */
export function classifyFields(fields: Record<string, string>): ClassifyResponse {
  let level: DataClassification = 'INTERNAL';
  const sensitiveFields: ClassifiedField[] = [];
  for (const [path, value] of Object.entries(fields)) {
    const field = detectField(path, value);
    if (field) {
      sensitiveFields.push(field);
      if (LEVEL_ORDER.indexOf(field.classification) > LEVEL_ORDER.indexOf(level)) level = field.classification;
    }
  }
  return { dataClassification: level, sensitiveFields };
}

/** Converte "chave: valor" por linha em mapa de campos (linhas sem ":" sao ignoradas). */
export function parseFieldLines(text: string): Record<string, string> {
  const fields: Record<string, string> = {};
  for (const line of text.split(/\r?\n/)) {
    const idx = line.indexOf(':');
    if (idx <= 0) continue;
    const key = line.slice(0, idx).trim();
    if (key) fields[key] = line.slice(idx + 1).trim();
  }
  return fields;
}

/** Justificativa aceita pela politica padrao: 20 a 500 caracteres apos trim. */
export const JUSTIFICATION_MIN = 20;
export const JUSTIFICATION_MAX = 500;
export const isValidJustification = (text: string) => {
  const length = text.trim().length;
  return length >= JUSTIFICATION_MIN && length <= JUSTIFICATION_MAX;
};
