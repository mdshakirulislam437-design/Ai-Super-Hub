import assert from 'node:assert/strict';
import test from 'node:test';
import type { BackendEnvironment } from '../src/config/environment.ts';
import { UsageLimitTracker } from '../src/middleware/rateLimit.middleware.ts';
import { BaseAIProvider } from '../src/providers/AIProvider.interface.ts';
import { StudyService } from '../src/services/study.service.ts';
import { InMemoryStudyStore } from '../src/services/study.store.ts';
import type {
  ProviderCapability,
  ProviderChatInput,
  ProviderChatOutput,
  ProviderModelDescriptor
} from '../src/types/api.types.ts';
import {
  STUDY_SUBJECTS,
  validatePracticeCheckRequest,
  validateSaveFlashcardDeckRequest,
  validateSaveMaterialRequest,
  validateSavePlanRequest,
  validateSaveQuizAttemptRequest,
  validateStudyAssistantRequest,
  validateStudyExplainRequest,
  validateStudyFlashcardsRequest,
  validateStudyLanguageRequest,
  validateStudyNotesRequest,
  validateStudyPracticeRequest,
  validateStudyQuizRequest,
  validateUpdateMaterialRequest
} from '../src/utils/studyValidation.ts';

const testEnv = {
  nodeEnv: 'test',
  isProduction: false,
  port: 8080,
  serviceName: 'AI Super Hub Study Test',
  allowedOrigins: [],
  firebaseProjectId: '',
  firestoreDatabaseId: '(default)',
  allowDevAuthBypass: false,
  enableStreaming: true,
  requestTimeoutMs: 30_000,
  imageRequestTimeoutMs: 60_000,
  videoRequestTimeoutMs: 90_000,
  audioRequestTimeoutMs: 45_000,
  sttRequestTimeoutMs: 90_000,
  maxImageUploadBytes: 5 * 1024 * 1024,
  maxAudioUploadBytes: 25 * 1024 * 1024,
  maxMessageLength: 8000,
  maxContextMessages: 12,
  rateLimitWindowMs: 60_000,
  rateLimitMaxRequests: 30,
  usageLimits: {
    freeDaily: 20,
    monthlyDaily: 200,
    sixMonthDaily: 500,
    perModelDaily: { advanced: 30, reasoning: 40, research: 25 },
    perTaskDaily: { reasoning: 40, research: 25 }
  },
  providerKeys: { gemini: '', openai: '', anthropic: '', deepseek: '' },
  otherProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  videoProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  audioProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  sttProvider: { apiKey: '', baseUrl: '', modelId: '', displayName: '' },
  researchSearch: {
    tavilyApiKey: '',
    braveApiKey: '',
    serperApiKey: '',
    semanticScholarApiKey: '',
    enableOpenAcademicSearch: false,
    openAlexMailto: ''
  }
} as unknown as BackendEnvironment;

const studentA = {
  uid: 'student_user_a',
  email: 'student_a@example.com',
  tier: 'free' as const,
  isDevBypass: false
};

const studentB = {
  uid: 'student_user_b',
  email: 'student_b@example.com',
  tier: 'free' as const,
  isDevBypass: false
};

class StubStudyProvider extends BaseAIProvider {
  readonly providerId = 'gemini' as const;
  readonly displayName = 'StubGeminiStudy';
  readonly capabilities: ProviderCapability[] = ['CHAT', 'FAST', 'ADVANCED', 'MULTILINGUAL'];
  protected readonly catalogModels: ProviderModelDescriptor[] = [
    {
      id: 'gemini-2.5-flash',
      displayName: 'Gemini 2.5 Flash',
      description: 'Test study model',
      categoryId: 'general',
      capabilities: ['CHAT', 'FAST', 'MULTILINGUAL'],
      supportsStreaming: false
    }
  ];

  private readonly stubResponseJson: Record<string, unknown>;
  lastUserMessage = '';
  lastSystemPrompt = '';

  constructor(stubResponseJson: Record<string, unknown>) {
    super('configured-study-test-key');
    this.stubResponseJson = stubResponseJson;
  }

  async generateChatCompletion(input: ProviderChatInput): Promise<ProviderChatOutput> {
    this.lastUserMessage = input.userMessage;
    this.lastSystemPrompt = input.systemPrompt;
    return {
      text: JSON.stringify(this.stubResponseJson),
      modelId: input.modelId,
      providerId: this.providerId
    };
  }
}

test('Study validators cover all 12 subjects and reject invalid inputs', () => {
  assert.equal(STUDY_SUBJECTS.length, 12);

  assert.throws(() => validateStudyAssistantRequest({ question: '?', subject: 'physics' }), /at least 2/);
  assert.throws(() => validateStudyExplainRequest({ topic: 'Gravity', mode: 'comparison' }), /second topic/);
  assert.throws(() => validateStudyNotesRequest({ topic: '', sourceText: 'short' }), /Provide a study topic/);
  assert.throws(() => validateStudyQuizRequest({ topic: 'Cells', questionCount: 99 }), /between 1 and 15/);
  assert.throws(() => validateStudyFlashcardsRequest({ topic: '', notesContent: '' }), /Provide a flashcard topic/);
  assert.throws(() => validateStudyPracticeRequest({ topic: 'Algebra', questionCount: 25 }), /between 1 and 10/);
  assert.throws(() => validatePracticeCheckRequest({ question: '2+2', userAnswer: '' }), /at least 1/);
  assert.throws(() => validateStudyLanguageRequest({ mode: 'invalid', topicOrText: 'hello' }), /Unsupported/);

  const okAssistant = validateStudyAssistantRequest({
    question: 'Why does ice float on water?',
    subject: 'physics',
    mode: 'step_by_step',
    language: 'bn'
  });
  assert.equal(okAssistant.subject, 'physics');
  assert.equal(okAssistant.language, 'bn');

  const okQuiz = validateStudyQuizRequest({
    topic: 'Photosynthesis',
    subject: 'biology',
    questionType: 'multiple_choice',
    difficulty: 'beginner',
    questionCount: 4
  });
  assert.equal(okQuiz.questionCount, 4);
  assert.equal(okQuiz.difficulty, 'beginner');
});

test('StudyService truthfully reports missing providers and never returns fake AI output', async () => {
  const service = new StudyService([], testEnv, new UsageLimitTracker(testEnv.usageLimits), new InMemoryStudyStore());
  const caps = service.getCapabilities();
  assert.equal(caps.aiStudyAvailable, false);
  assert.equal(caps.supportedSubjects.length, 12);
  assert.ok(caps.limitationsNote.includes('No AI provider key'));

  await assert.rejects(
    () =>
      service.askAssistant(
        validateStudyAssistantRequest({ question: 'Explain gravity', subject: 'physics' }),
        studentA
      ),
    (err: unknown) => typeof err === 'object' && err !== null && (err as { code?: string }).code === 'NO_AI_PROVIDER'
  );
});

test('StudyService executes assistant, explanation, notes, quiz, flashcards, practice, and language learning', async () => {
  const store = new InMemoryStudyStore();
  const tracker = new UsageLimitTracker(testEnv.usageLimits);

  // Assistant
  const assistantProvider = new StubStudyProvider({
    title: 'Buoyancy & Density',
    answer: 'Ice floats because hydrogen bonding forms an open lattice that makes ice less dense than liquid water.',
    steps: ['Liquid water molecules pack closely.', 'Below 0°C they lock into a hexagonal crystal lattice.'],
    examples: ['Ice cubes floating in a glass of water'],
    keyTakeaways: ['Density of ice (~0.92 g/cm³) < liquid water (~1.00 g/cm³)'],
    followUpSuggestions: ['How does this affect aquatic life in winter?']
  });
  const assistantService = new StudyService([assistantProvider], testEnv, tracker, store);
  const assistantRes = await assistantService.askAssistant(
    validateStudyAssistantRequest({
      question: 'Why does ice float on water?',
      subject: 'general_science',
      mode: 'step_by_step',
      language: 'en'
    }),
    studentA
  );
  assert.equal(assistantRes.steps.length, 2);
  assert.ok(assistantRes.savedMaterialId);

  // Explanation comparison
  const explainProvider = new StubStudyProvider({
    title: 'Mitosis vs Meiosis',
    explanation: 'Mitosis produces two identical diploid cells, while meiosis produces four genetically unique haploid gametes.',
    definitions: ['Diploid: two full sets of chromosomes'],
    importantPoints: ['Mitosis = growth & repair', 'Meiosis = sexual reproduction'],
    comparisonPoints: ['Mitosis has 1 division; Meiosis has 2 divisions']
  });
  const explainService = new StudyService([explainProvider], testEnv, tracker, store);
  const explainRes = await explainService.explainTopic(
    validateStudyExplainRequest({
      topic: 'Mitosis',
      compareWithTopic: 'Meiosis',
      subject: 'biology',
      mode: 'comparison'
    }),
    studentA
  );
  assert.equal(explainRes.comparisonPoints.length, 1);

  // Notes from document
  const notesProvider = new StubStudyProvider({
    title: 'Chapter 3 Physics Summary',
    content: 'Newton described three laws relating net force, mass, and acceleration.',
    keyPoints: ['F = ma', 'Inertia resists change in motion'],
    revisionBullets: ['Check units in Newtons (kg·m/s²)']
  });
  const notesService = new StudyService([notesProvider], testEnv, tracker, store);
  const notesRes = await notesService.generateNotes(
    validateStudyNotesRequest({
      topic: 'Forces',
      sourceText: 'Chapter 3 discusses inertia, force equals mass times acceleration, and action-reaction pairs.',
      sourceFileName: 'physics_ch3.pdf',
      subject: 'physics',
      mode: 'from_document'
    }),
    studentA
  );
  assert.equal(notesRes.sourceFileName, 'physics_ch3.pdf');

  // Quiz generation
  const quizProvider = new StubStudyProvider({
    title: 'Cell Biology Quiz',
    questions: [
      {
        id: 'q1',
        type: 'multiple_choice',
        prompt: 'Which organelle produces most ATP?',
        options: ['Ribosome', 'Mitochondrion', 'Golgi body', 'Lysosome'],
        correctAnswer: 'Mitochondrion',
        explanation: 'Mitochondria carry out aerobic cellular respiration.'
      }
    ]
  });
  const quizService = new StudyService([quizProvider], testEnv, tracker, store);
  const quizRes = await quizService.generateQuiz(
    validateStudyQuizRequest({ topic: 'Cell Organelles', subject: 'biology', questionCount: 3 }),
    studentA
  );
  assert.equal(quizRes.questions[0]?.correctAnswer, 'Mitochondrion');

  // Flashcards + Practice + Language Learning
  const fcProvider = new StubStudyProvider({
    title: 'ICT Basics',
    cards: [{ id: 'c1', front: 'What is HTTP?', back: 'Hypertext Transfer Protocol', hint: 'Web protocol' }]
  });
  const fcService = new StudyService([fcProvider], testEnv, tracker, store);
  const fcRes = await fcService.generateFlashcards(
    validateStudyFlashcardsRequest({ topic: 'Networking', subject: 'ict', cardCount: 3 }),
    studentA
  );
  assert.equal(fcRes.cards.length, 1);
  assert.ok(fcRes.savedDeckId);

  const practiceProvider = new StubStudyProvider({
    isCorrect: true,
    feedback: 'Great job! x = 5 satisfies 2x + 3 = 13.',
    stepByStepExplanation: ['Subtract 3: 2x = 10', 'Divide by 2: x = 5'],
    keyMistake: ''
  });
  const practiceService = new StudyService([practiceProvider], testEnv, tracker, store);
  const checkRes = await practiceService.checkPracticeAnswer(
    validatePracticeCheckRequest({
      question: 'Solve 2x + 3 = 13',
      expectedAnswer: '5',
      userAnswer: '5',
      subject: 'mathematics'
    }),
    studentA
  );
  assert.equal(checkRes.isCorrect, true);

  const langProvider = new StubStudyProvider({
    title: 'Greetings in Bengali',
    lessonText: 'Polite greetings and everyday conversation starters.',
    vocabularyItems: [
      {
        term: 'ধন্যবাদ',
        pronunciation: 'Dhonnobad',
        meaning: 'Thank you',
        exampleSentence: 'সাহায্যের জন্য ধন্যবাদ।',
        translatedSentence: 'Thank you for your help.'
      }
    ],
    grammarRules: ['Use আপনি (apni) for polite address.'],
    practicePrompts: ['Write a short greeting to a teacher.']
  });
  const langService = new StudyService([langProvider], testEnv, tracker, store);
  const langRes = await langService.runLanguageLearning(
    validateStudyLanguageRequest({
      mode: 'vocabulary',
      targetLanguage: 'bn',
      nativeLanguage: 'en',
      topicOrText: 'Polite greetings'
    }),
    studentA
  );
  assert.equal(langRes.vocabularyItems[0]?.term, 'ধন্যবাদ');
});

test('StudyService isolates materials, flashcard decks, quiz attempts, and plans per user', async () => {
  const store = new InMemoryStudyStore();
  const service = new StudyService([], testEnv, new UsageLimitTracker(testEnv.usageLimits), store);

  const matA = await service.saveMaterial(
    validateSaveMaterialRequest({
      materialType: 'notes',
      subject: 'chemistry',
      title: 'Organic Functional Groups',
      content: 'Alcohols (-OH), Carboxylic acids (-COOH)',
      isBookmarked: true
    }),
    studentA
  );
  const deckA = await service.saveDeck(
    validateSaveFlashcardDeckRequest({
      title: 'Chemistry Ions',
      subject: 'chemistry',
      cards: [{ id: '1', front: 'Na+', back: 'Sodium ion', status: 'new' }]
    }),
    studentA
  );
  const attemptA = await service.saveQuizAttempt(
    validateSaveQuizAttemptRequest({
      title: 'Chemistry Quiz',
      topic: 'Acids',
      subject: 'chemistry',
      difficulty: 'beginner',
      totalQuestions: 5,
      correctCount: 4,
      incorrectQuestions: []
    }),
    studentA
  );
  const planA = await service.savePlan(
    validateSavePlanRequest({
      goalTitle: 'Finish Organic Chapter',
      subject: 'chemistry',
      timeframe: 'weekly',
      targetDate: '2026-12-12',
      tasks: [{ id: 't1', title: 'Review functional groups', isCompleted: false }]
    }),
    studentA
  );

  // Student B cannot see or mutate Student A's records
  assert.equal((await service.listMaterials(studentB, {})).length, 0);
  assert.equal((await service.listDecks(studentB)).length, 0);
  assert.equal((await service.listQuizAttempts(studentB)).length, 0);
  assert.equal((await service.listPlans(studentB)).length, 0);

  await assert.rejects(
    () => service.updateMaterial(matA.id, studentB, validateUpdateMaterialRequest({ isBookmarked: false })),
    (err: unknown) => typeof err === 'object' && err !== null && (err as { code?: string }).code === 'FORBIDDEN'
  );
  await assert.rejects(
    () => service.deleteDeck(deckA.id, studentB),
    (err: unknown) => typeof err === 'object' && err !== null && (err as { code?: string }).code === 'FORBIDDEN'
  );
  await assert.rejects(
    () => service.deleteQuizAttempt(attemptA.id, studentB),
    (err: unknown) => typeof err === 'object' && err !== null && (err as { code?: string }).code === 'FORBIDDEN'
  );
  await assert.rejects(
    () => service.deletePlan(planA.id, studentB),
    (err: unknown) => typeof err === 'object' && err !== null && (err as { code?: string }).code === 'FORBIDDEN'
  );

  // Student A can update and delete cleanly
  const toggled = await service.updateMaterial(matA.id, studentA, validateUpdateMaterialRequest({ isBookmarked: false }));
  assert.equal(toggled.isBookmarked, false);
  assert.equal(await service.deleteMaterial(matA.id, studentA), true);
  assert.equal(await service.deleteDeck(deckA.id, studentA), true);
  assert.equal(await service.deleteQuizAttempt(attemptA.id, studentA), true);
  assert.equal(await service.deletePlan(planA.id, studentA), true);
});
