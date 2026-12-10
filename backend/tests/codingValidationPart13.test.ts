import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  detectDestructiveSqlKeywords,
  normalizeCodingLanguage,
  normalizeSeverity,
  sanitizeCredentialPlaceholders,
  SUPPORTED_CODING_LANGUAGES,
  validateCodingConvertRequest,
  validateCodingDebugRequest,
  validateCodingGenerateRequest,
  validateCodingProjectPlanRequest,
  validateCodingReviewRequest
} from '../src/utils/codingValidation.ts';
import { InMemoryCodingHistoryStore } from '../src/services/codingHistory.store.ts';
import type { CodingHistoryItemDto } from '../src/types/coding.types.ts';

test('normalizeCodingLanguage accepts all 17 supported languages and rejects unknown', () => {
  assert.equal(SUPPORTED_CODING_LANGUAGES.length, 17);
  for (const lang of SUPPORTED_CODING_LANGUAGES) {
    assert.equal(normalizeCodingLanguage(lang.toLowerCase()), lang);
  }
  assert.throws(() => normalizeCodingLanguage('UnknownLang'), /Unsupported/);
});

test('sanitizeCredentialPlaceholders strips leaked Google, OpenAI, GitHub, and Bearer keys', () => {
  const dirty = [
    'const key1 = "AIzaSyD1234567890abcdefghijk";',
    'const key2 = "sk-proj-1234567890abcdefghijk";',
    'const key3 = "ghp_1234567890abcdefghijklmnop";',
    'Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig'
  ].join('\n');
  const clean = sanitizeCredentialPlaceholders(dirty);
  assert.ok(!clean.includes('AIzaSy'));
  assert.ok(!clean.includes('sk-proj-'));
  assert.ok(!clean.includes('ghp_123'));
  assert.ok(clean.includes('<YOUR_API_KEY>'));
  assert.ok(clean.includes('<YOUR_SECRET_KEY>'));
  assert.ok(clean.includes('<YOUR_GITHUB_TOKEN>'));
  assert.ok(clean.includes('Bearer <YOUR_ACCESS_TOKEN>'));
});

test('detectDestructiveSqlKeywords flags DROP, TRUNCATE, and unfiltered DELETE', () => {
  const safeWarnings = detectDestructiveSqlKeywords('SELECT id, email FROM users WHERE active = true;');
  assert.equal(safeWarnings.length, 0);

  const dropWarnings = detectDestructiveSqlKeywords('DROP TABLE users; TRUNCATE TABLE logs; DELETE FROM sessions;');
  assert.equal(dropWarnings.length, 3);
});

test('coding request validators enforce required fields and normalize severities', () => {
  const gen = validateCodingGenerateRequest({
    prompt: 'Create a REST API in Go',
    language: 'go',
    framework: 'net/http',
    platform: 'Backend'
  });
  assert.equal(gen.language, 'Go');

  assert.throws(() => validateCodingDebugRequest({ language: 'Kotlin' }), /Provide source code/);

  const debugValid = validateCodingDebugRequest({
    language: 'Kotlin',
    errorMessage: 'NullPointerException at MainActivity.kt:42'
  });
  assert.equal(debugValid.language, 'Kotlin');

  const convert = validateCodingConvertRequest({
    code: 'public class Hello {}',
    sourceLanguage: 'Java',
    targetLanguage: 'Kotlin'
  });
  assert.equal(convert.sourceLanguage, 'Java');
  assert.equal(convert.targetLanguage, 'Kotlin');

  assert.equal(normalizeSeverity('critical'), 'Critical');
  assert.equal(normalizeSeverity('HIGH'), 'High');
  assert.equal(normalizeSeverity('other'), 'Suggestion');

  assert.throws(() => validateCodingReviewRequest({ code: 'x', language: 'Python' }), /at least 4/);

  const plan = validateCodingProjectPlanRequest({
    projectDescription: 'Build a habit tracker app in Kotlin Compose',
    suppliedFiles: [{ path: 'app/Main.kt', content: 'fun main() {}' }]
  });
  assert.equal(plan.suppliedFiles.length, 1);
});

test('InMemoryCodingHistoryStore enforces per-user ownership for update and delete', async () => {
  const store = new InMemoryCodingHistoryStore();
  const item: CodingHistoryItemDto = {
    id: 'code_1',
    userId: 'uid_alice',
    title: 'Login Screen',
    mode: 'generate',
    prompt: 'Create Android login screen',
    language: 'Kotlin',
    framework: 'Jetpack Compose',
    codeSnippet: '@Composable fun Login() {}',
    explanation: 'Compose login screen',
    isFavorite: false,
    createdAt: '2026-12-03T10:00:00Z',
    updatedAt: '2026-12-03T10:00:00Z'
  };
  await store.saveItem(item);

  assert.equal((await store.listItems('uid_alice', 20)).length, 1);
  assert.equal((await store.listItems('uid_bob', 20)).length, 0);

  await assert.rejects(() => store.updateItem('code_1', 'uid_bob', { isFavorite: true }), /permission/);
  await assert.rejects(() => store.deleteItem('code_1', 'uid_bob'), /permission/);

  const updated = await store.updateItem('code_1', 'uid_alice', { isFavorite: true, title: 'Auth Login' });
  assert.equal(updated.isFavorite, true);
  assert.equal(updated.title, 'Auth Login');

  const deleted = await store.deleteItem('code_1', 'uid_alice');
  assert.equal(deleted, true);
});
