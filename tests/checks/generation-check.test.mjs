import { test } from 'node:test';
import assert from 'node:assert/strict';
import { verifyAttemptStart, verifyResult, checkGeneration } from './generation-check.mjs';
import { mkdtemp, readFile, unlink, rmdir } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('Без ключа принимается только NOT_CONFIGURED без сохранения', () => {
  verifyResult({ status: 'FAILED', error: { code: 'NOT_CONFIGURED' } }, { items: [] }, true);
  for (const code of ['MODEL_TIMEOUT', 'DOCUMENT_NO_TEXT', 'ML_NOT_CONFIGURED'])
    assert.throws(() => verifyResult({ status: 'FAILED', error: { code } }, { items: [] }, true));
  assert.throws(() => verifyResult({ status: 'FAILED', error: { code: 'NOT_CONFIGURED' } }, { items: [{}] }, true));
});
test('Успех требует сохранённый тест правильного ID, числа и типа', () => {
  const status = { status: 'COMPLETED', quizId: 'quiz' };
  const quiz = { id: 'quiz', questionCount: 5, questionType: 'SINGLE_CHOICE' };
  verifyResult(status, { items: [quiz] });
  for (const items of [[], [quiz, quiz], [{ ...quiz, id: 'other' }], [{ ...quiz, questionCount: 3 }], [{ ...quiz, questionType: 'TRUE_FALSE' }]])
    assert.throws(() => verifyResult(status, { items }));
});
test('Отказ модели не превращается в зелёный результат и печатает только безопасный код', () => {
  assert.throws(() => verifyResult({ status: 'FAILED', error: { code: 'INVALID_MODEL_OUTPUT' } }, { items: [] }), /INVALID_MODEL_OUTPUT/);
  assert.throws(() => verifyResult({ status: 'FAILED', error: { code: 'secret=private' } }, { items: [] }), error => error.message.includes('UNKNOWN') && !error.message.includes('private'));
});

const attemptId = '22222222-2222-4222-8222-222222222222';
const quizId = '33333333-3333-4333-8333-333333333333';
const attemptDetail = {
  attempt: { id: attemptId, quiz: { id: quizId }, status: 'IN_PROGRESS', answeredCount: 0 },
  questions: Array.from({ length: 5 }, (_, index) => ({
    position: index + 1, text: `Question ${index + 1}`, options: [{ text: 'Option A' }, { text: 'Option B' }],
  })),
  answers: [],
  currentPosition: 1,
};

test('Проверка старта отклоняет неверный тест, число вопросов, состояние, UUID и утечку ключа', () => {
  verifyAttemptStart(attemptDetail, quizId, 5);
  assert.throws(() => verifyAttemptStart(attemptDetail, 'another-quiz', 5), /другому тесту/);
  assert.throws(() => verifyAttemptStart(attemptDetail, quizId, 10), /число вопросов/);
  assert.throws(() => verifyAttemptStart({ ...attemptDetail, attempt: { ...attemptDetail.attempt, status: 'COMPLETED' } }, quizId, 5), /IN_PROGRESS/);
  assert.throws(() => verifyAttemptStart({ ...attemptDetail, attempt: { ...attemptDetail.attempt, id: 'invalid' } }, quizId, 5), /UUID/);
  const withKeys = structuredClone(attemptDetail);
  withKeys.questions[4].correctOptionIds = ['option'];
  assert.throws(() => verifyAttemptStart(withKeys, quizId, 5), /закрытые поля/);
  const withMarker = structuredClone(attemptDetail);
  withMarker.questions[4].options[0].isCorrect = false;
  assert.throws(() => verifyAttemptStart(withMarker, quizId, 5), /закрытые поля/);
});

async function checkHttpScenario(t, expectUnconfigured) {
  const id = '11111111-1111-4111-8111-111111111111';
  let users = 0, starts = 0, reads = 0, attemptStarts = 0, generationKey;
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    const path = new URL(url).pathname;
    const json = (value, status = 200, headers = {}) => new Response(JSON.stringify(value), { status, headers });
    if (path === '/api/auth/register') return json({ token: `private-token-${++users}` });
    if (path === '/api/materials') {
      assert.ok(options.body instanceof FormData);
      return json({ material: { id: 'material' } }, 201);
    }
    if (path === '/api/quizzes' && options.method === 'POST') {
      const body = JSON.parse(options.body);
      if (body.questionCount === 20) return json({}, 400);
      if (body.questionCount === 10) return json({}, 409);
      starts++;
      generationKey = options.headers['Idempotency-Key'];
      assert.ok(generationKey);
      return json({ id }, 202, { Location: `/api/generation-jobs/${id}` });
    }
    if (path.startsWith('/api/generation-jobs/')) {
      if (!options.headers.Authorization) return json({}, 401);
      if (options.headers.Authorization.endsWith('private-token-2')) return json({}, 404);
      return json(expectUnconfigured ? { id, status: 'FAILED', error: { code: 'NOT_CONFIGURED' } }
        : { id, status: 'COMPLETED', quizId });
    }
    if (path === '/api/quizzes' && options.method === 'GET') {
      reads++;
      return json({ items: expectUnconfigured ? [] : [{ id: quizId, questionCount: 5, questionType: 'SINGLE_CHOICE' }] });
    }
    if (path === `/api/quizzes/${quizId}/attempts`) {
      attemptStarts++;
      assert.equal(reads, 2);
      assert.equal(options.method, 'POST');
      assert.equal(options.body, undefined);
      assert.equal(options.headers.Authorization, 'Bearer private-token-1');
      assert.match(options.headers['Idempotency-Key'], /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i);
      assert.notEqual(options.headers['Idempotency-Key'], generationKey);
      return json(attemptDetail, 201);
    }
    throw new Error('Unexpected request');
  });
  const directory = await mkdtemp(join(tmpdir(), 'generation-check-'));
  const report = join(directory, 'result.json');
  try {
    await checkGeneration({ baseUrl: 'http://test.invalid', report, expectUnconfigured });
    const text = await readFile(report, 'utf8');
    const evidence = JSON.parse(text);
    assert.equal(evidence.result, 'PASSED');
    assert.equal(attemptStarts, expectUnconfigured ? 0 : 1);
    if (expectUnconfigured) {
      assert.equal(evidence.errorCode, 'NOT_CONFIGURED');
      assert.ok(!Object.hasOwn(evidence, 'attemptId'));
    } else {
      assert.equal(evidence.quizId, quizId);
      assert.equal(evidence.savedQuestionCount, 5);
      assert.equal(evidence.attemptId, attemptId);
      assert.equal(evidence.attemptStartStatus, 'IN_PROGRESS');
      assert.equal(evidence.attemptQuestionCount, 5);
    }
    assert.equal(starts, 2); // Одна генерация и проверка идемпотентного повтора.
    assert.equal(reads, 2);
    assert.ok(!text.includes('private-token'));
  } finally { await unlink(report); await rmdir(directory); }
}

test('API-сценарий запускает попытку с новым ключом и записывает безопасный отчёт', t => checkHttpScenario(t, false));
test('NOT_CONFIGURED не запускает попытку', t => checkHttpScenario(t, true));

test('Приёмка поддерживает 10 вопросов выбранного типа и ловит расхождение настроек', () => {
  const status = { status: 'COMPLETED', quizId: 'quiz' };
  const quiz = { id: 'quiz', questionCount: 10, questionType: 'MULTIPLE_CHOICE' };
  const expected = { questionCount: 10, questionType: 'MULTIPLE_CHOICE' };
  verifyResult(status, { items: [quiz] }, false, expected);
  assert.throws(() => verifyResult(status, { items: [{ ...quiz, questionCount: 5 }] }, false, expected));
  assert.throws(() => verifyResult(status, { items: [{ ...quiz, questionType: 'SINGLE_CHOICE' }] }, false, expected));
});
