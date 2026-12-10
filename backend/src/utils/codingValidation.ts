import type { RequestedProviderId } from '../types/api.types.ts';
import type { CodingExplainStyle, CodingProjectFileDto, CodingSeverity } from '../types/coding.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

const VALID_PROVIDERS = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);

function validateProviderId(raw: unknown): RequestedProviderId {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'auto';
  const norm = raw.trim().toLowerCase();
  if (!VALID_PROVIDERS.has(norm)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported provider: "${raw}".`);
  }
  return norm as RequestedProviderId;
}

function validateModelId(raw: unknown): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'reasoning';
  return raw.trim().slice(0, 80);
}

function validateLanguageCode(raw: unknown): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'auto';
  const trimmed = raw.trim().slice(0, 32);
  const found = SUPPORTED_LANGUAGES.find((l) => l.code.toLowerCase() === trimmed.toLowerCase());
  return found ? found.code : trimmed;
}

export const SUPPORTED_CODING_LANGUAGES = [
  'Kotlin',
  'Java',
  'JavaScript',
  'TypeScript',
  'Python',
  'Dart',
  'Swift',
  'C',
  'C++',
  'C#',
  'PHP',
  'Go',
  'Rust',
  'HTML',
  'CSS',
  'SQL',
  'Bash'
] as const;

const CODING_LANGUAGE_MAP = new Map<string, string>(
  SUPPORTED_CODING_LANGUAGES.map((lang) => [lang.toLowerCase(), lang])
);

const EXPLAIN_STYLES = new Set<CodingExplainStyle>([
  'simple',
  'detailed',
  'line_by_line',
  'function_by_function',
  'variables_state',
  'architecture'
]);

const MAX_PROMPT_LENGTH = 8000;
const MAX_CODE_LENGTH = 48000;
const MAX_TRACE_LENGTH = 16000;
const MAX_PROJECT_FILES = 15;
const MAX_PROJECT_FILE_CHARS = 16000;

export function normalizeCodingLanguage(raw: unknown, field = 'language'): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) {
    return 'Kotlin';
  }
  const matched = CODING_LANGUAGE_MAP.get(raw.trim().toLowerCase());
  if (!matched) {
    throw new AppHttpError(
      400,
      'UNSUPPORTED_CODING_LANGUAGE',
      `Unsupported ${field} "${raw}". Supported languages: ${SUPPORTED_CODING_LANGUAGES.join(', ')}.`
    );
  }
  return matched;
}

function assertObject(rawBody: unknown): Record<string, unknown> {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  return rawBody as Record<string, unknown>;
}

function requireText(raw: unknown, field: string, minLen: number, maxLen: number): string {
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be a string.`);
  }
  const trimmed = raw.trim();
  if (trimmed.length < minLen) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be at least ${minLen} characters.`);
  }
  if (trimmed.length > maxLen) {
    throw new AppHttpError(400, 'PAYLOAD_TOO_LARGE', `Field "${field}" exceeds ${maxLen} characters.`);
  }
  return trimmed;
}

function optionalText(raw: unknown, maxLen: number): string {
  if (typeof raw !== 'string') return '';
  return raw.trim().slice(0, maxLen);
}

/**
 * Redacts common literal credential shapes in AI-generated API or code examples
 * so private credentials are never echoed as real keys.
 */
export function sanitizeCredentialPlaceholders(text: string): string {
  return text
    .replace(/\bAIza[0-9A-Za-z_-]{20,}\b/g, '<YOUR_API_KEY>')
    .replace(/\bsk-(?:proj-|ant-api\d+-)?[0-9A-Za-z_-]{16,}\b/g, '<YOUR_SECRET_KEY>')
    .replace(/\bghp_[0-9A-Za-z]{20,}\b/g, '<YOUR_GITHUB_TOKEN>')
    .replace(/\bBearer\s+[A-Za-z0-9._-]{24,}\b/gi, 'Bearer <YOUR_ACCESS_TOKEN>');
}

export function normalizeSeverity(raw: unknown): CodingSeverity {
  const s = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
  switch (s) {
    case 'critical':
      return 'Critical';
    case 'high':
      return 'High';
    case 'medium':
      return 'Medium';
    case 'low':
      return 'Low';
    default:
      return 'Suggestion';
  }
}

export function detectDestructiveSqlKeywords(sql: string): string[] {
  const patterns: Array<[RegExp, string]> = [
    [/\bDROP\s+(?:TABLE|DATABASE|SCHEMA|VIEW|INDEX)\b/i, 'DROP statement detected — verify backup before running manually.'],
    [/\bTRUNCATE\s+TABLE\b/i, 'TRUNCATE statement detected — deletes all table rows permanently.'],
    [/\bDELETE\s+FROM\b(?![^;]*\bWHERE\b)/i, 'Unfiltered DELETE FROM without WHERE clause detected.'],
    [/\bALTER\s+TABLE\b[^;]*\bDROP\b/i, 'ALTER TABLE ... DROP detected — destructive schema change.']
  ];
  return patterns.filter(([re]) => re.test(sql)).map(([, msg]) => msg);
}

export interface ValidatedCodingCommon {
  provider: RequestedProviderId;
  model: string;
  responseLanguage: string;
  projectReference: string;
}

function parseCommon(body: Record<string, unknown>): ValidatedCodingCommon {
  return {
    provider: validateProviderId(body.provider),
    model: validateModelId(body.model ?? 'reasoning'),
    responseLanguage: validateLanguageCode(body.responseLanguage),
    projectReference: optionalText(body.projectReference, 128)
  };
}

export interface ValidatedCodingGenerateInput extends ValidatedCodingCommon {
  prompt: string;
  language: string;
  framework: string;
  platform: string;
}

export function validateCodingGenerateRequest(rawBody: unknown): ValidatedCodingGenerateInput {
  const body = assertObject(rawBody);
  return {
    ...parseCommon(body),
    prompt: requireText(body.prompt, 'prompt', 3, MAX_PROMPT_LENGTH),
    language: normalizeCodingLanguage(body.language),
    framework: optionalText(body.framework, 80) || 'Standard / None',
    platform: optionalText(body.platform, 80) || 'Cross-platform'
  };
}

export interface ValidatedCodingExplainInput extends ValidatedCodingCommon {
  code: string;
  language: string;
  explainStyle: CodingExplainStyle;
}

export function validateCodingExplainRequest(rawBody: unknown): ValidatedCodingExplainInput {
  const body = assertObject(rawBody);
  const rawStyle = typeof body.explainStyle === 'string' ? body.explainStyle.trim().toLowerCase() : 'detailed';
  const explainStyle: CodingExplainStyle = EXPLAIN_STYLES.has(rawStyle as CodingExplainStyle)
    ? (rawStyle as CodingExplainStyle)
    : 'detailed';
  return {
    ...parseCommon(body),
    code: requireText(body.code, 'code', 2, MAX_CODE_LENGTH),
    language: normalizeCodingLanguage(body.language),
    explainStyle
  };
}

export interface ValidatedCodingDebugInput extends ValidatedCodingCommon {
  sourceCode: string;
  errorMessage: string;
  stackTrace: string;
  buildOutput: string;
  expectedBehavior: string;
  actualBehavior: string;
  language: string;
}

export function validateCodingDebugRequest(rawBody: unknown): ValidatedCodingDebugInput {
  const body = assertObject(rawBody);
  const sourceCode = optionalText(body.sourceCode, MAX_CODE_LENGTH);
  const errorMessage = optionalText(body.errorMessage, MAX_TRACE_LENGTH);
  const stackTrace = optionalText(body.stackTrace, MAX_TRACE_LENGTH);
  const buildOutput = optionalText(body.buildOutput, MAX_TRACE_LENGTH);
  if (!sourceCode && !errorMessage && !stackTrace && !buildOutput) {
    throw new AppHttpError(
      400,
      'INVALID_REQUEST',
      'Provide source code, an error message, stack trace, or build output to debug.'
    );
  }
  return {
    ...parseCommon(body),
    sourceCode,
    errorMessage,
    stackTrace,
    buildOutput,
    expectedBehavior: optionalText(body.expectedBehavior, 2000),
    actualBehavior: optionalText(body.actualBehavior, 2000),
    language: normalizeCodingLanguage(body.language)
  };
}

export interface ValidatedCodingReviewInput extends ValidatedCodingCommon {
  code: string;
  language: string;
  focusAreas: string[];
}

export function validateCodingReviewRequest(rawBody: unknown): ValidatedCodingReviewInput {
  const body = assertObject(rawBody);
  const focusAreas = Array.isArray(body.focusAreas)
    ? body.focusAreas.filter((x): x is string => typeof x === 'string').map((x) => x.trim().slice(0, 60)).slice(0, 10)
    : [];
  return {
    ...parseCommon(body),
    code: requireText(body.code, 'code', 4, MAX_CODE_LENGTH),
    language: normalizeCodingLanguage(body.language),
    focusAreas
  };
}

export interface ValidatedCodingRefactorInput extends ValidatedCodingCommon {
  code: string;
  language: string;
  goals: string[];
}

export function validateCodingRefactorRequest(rawBody: unknown): ValidatedCodingRefactorInput {
  const body = assertObject(rawBody);
  const goals = Array.isArray(body.goals)
    ? body.goals.filter((x): x is string => typeof x === 'string').map((x) => x.trim().slice(0, 80)).slice(0, 10)
    : [];
  return {
    ...parseCommon(body),
    code: requireText(body.code, 'code', 4, MAX_CODE_LENGTH),
    language: normalizeCodingLanguage(body.language),
    goals
  };
}

export interface ValidatedCodingConvertInput extends ValidatedCodingCommon {
  code: string;
  sourceLanguage: string;
  targetLanguage: string;
  sourceFramework: string;
  targetFramework: string;
}

export function validateCodingConvertRequest(rawBody: unknown): ValidatedCodingConvertInput {
  const body = assertObject(rawBody);
  return {
    ...parseCommon(body),
    code: requireText(body.code, 'code', 2, MAX_CODE_LENGTH),
    sourceLanguage: normalizeCodingLanguage(body.sourceLanguage, 'sourceLanguage'),
    targetLanguage: normalizeCodingLanguage(body.targetLanguage, 'targetLanguage'),
    sourceFramework: optionalText(body.sourceFramework, 80) || 'None',
    targetFramework: optionalText(body.targetFramework, 80) || 'None'
  };
}

export interface ValidatedCodingSqlInput extends ValidatedCodingCommon {
  prompt: string;
  dialect: string;
  taskKind: string;
  schemaOrQuery: string;
}

export function validateCodingSqlRequest(rawBody: unknown): ValidatedCodingSqlInput {
  const body = assertObject(rawBody);
  return {
    ...parseCommon(body),
    prompt: requireText(body.prompt, 'prompt', 3, MAX_PROMPT_LENGTH),
    dialect: optionalText(body.dialect, 40) || 'PostgreSQL',
    taskKind: optionalText(body.taskKind, 40) || 'generate',
    schemaOrQuery: optionalText(body.schemaOrQuery, MAX_CODE_LENGTH)
  };
}

export interface ValidatedCodingRegexInput extends ValidatedCodingCommon {
  prompt: string;
  pattern: string;
  flavor: string;
  sampleInputs: string[];
}

export function validateCodingRegexRequest(rawBody: unknown): ValidatedCodingRegexInput {
  const body = assertObject(rawBody);
  const prompt = optionalText(body.prompt, MAX_PROMPT_LENGTH);
  const pattern = optionalText(body.pattern, 1000);
  if (!prompt && !pattern) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide a regex description or pattern.');
  }
  const sampleInputs = Array.isArray(body.sampleInputs)
    ? body.sampleInputs.filter((x): x is string => typeof x === 'string').map((s) => s.slice(0, 500)).slice(0, 12)
    : [];
  return {
    ...parseCommon(body),
    prompt: prompt || `Explain regex pattern: ${pattern}`,
    pattern,
    flavor: optionalText(body.flavor, 40) || 'PCRE / JavaScript / Java',
    sampleInputs
  };
}

export interface ValidatedCodingApiInput extends ValidatedCodingCommon {
  prompt: string;
  taskKind: string;
  language: string;
  authPattern: string;
  endpointOrError: string;
}

export function validateCodingApiRequest(rawBody: unknown): ValidatedCodingApiInput {
  const body = assertObject(rawBody);
  return {
    ...parseCommon(body),
    prompt: requireText(body.prompt, 'prompt', 3, MAX_PROMPT_LENGTH),
    taskKind: optionalText(body.taskKind, 60) || 'endpoint',
    language: normalizeCodingLanguage(body.language ?? 'TypeScript'),
    authPattern: optionalText(body.authPattern, 60) || 'Bearer JWT',
    endpointOrError: optionalText(body.endpointOrError, MAX_TRACE_LENGTH)
  };
}

export interface ValidatedCodingProjectPlanInput extends ValidatedCodingCommon {
  projectDescription: string;
  targetStack: string;
  requestedFilePath: string;
  suppliedFiles: CodingProjectFileDto[];
}

export function validateCodingProjectPlanRequest(rawBody: unknown): ValidatedCodingProjectPlanInput {
  const body = assertObject(rawBody);
  const suppliedFiles: CodingProjectFileDto[] = [];
  if (Array.isArray(body.suppliedFiles)) {
    for (const rawFile of body.suppliedFiles.slice(0, MAX_PROJECT_FILES)) {
      if (!rawFile || typeof rawFile !== 'object') continue;
      const obj = rawFile as Record<string, unknown>;
      const filePath = typeof obj.path === 'string' ? obj.path.trim().slice(0, 260) : '';
      if (!filePath) continue;
      const content = typeof obj.content === 'string' ? obj.content.slice(0, MAX_PROJECT_FILE_CHARS) : undefined;
      suppliedFiles.push({ path: filePath, content });
    }
  }
  return {
    ...parseCommon(body),
    projectDescription: requireText(body.projectDescription, 'projectDescription', 4, MAX_PROMPT_LENGTH),
    targetStack: optionalText(body.targetStack, 120) || 'Kotlin + Jetpack Compose',
    requestedFilePath: optionalText(body.requestedFilePath, 240),
    suppliedFiles
  };
}
