import type { RequestedProviderId } from '../types/api.types.ts';
import type {
  ExplanationMode,
  FlashcardStatus,
  LanguageLearningMode,
  NotesMode,
  QuizQuestionType,
  StudyAssistantMode,
  StudyDifficulty,
  StudyMaterialType,
  StudyPlanTimeframe,
  StudySubjectDescriptor,
  StudySubjectId
} from '../types/study.types.ts';
import { AppHttpError, SUPPORTED_LANGUAGES } from './validation.ts';

const VALID_PROVIDERS = new Set<string>(['auto', 'gemini', 'openai', 'claude', 'deepseek', 'other']);

export const STUDY_SUBJECTS: StudySubjectDescriptor[] = [
  { id: 'mathematics', name: 'Mathematics', description: 'Arithmetic, algebra, geometry, calculus, and probability' },
  { id: 'physics', name: 'Physics', description: 'Mechanics, waves, electricity, optics, and thermodynamics' },
  { id: 'chemistry', name: 'Chemistry', description: 'Atoms, reactions, organic chemistry, stoichiometry, and equations' },
  { id: 'biology', name: 'Biology', description: 'Cells, genetics, human physiology, ecology, and evolution' },
  { id: 'english', name: 'English', description: 'Grammar, comprehension, composition, vocabulary, and literature' },
  { id: 'bengali', name: 'Bengali', description: 'বাংলা ব্যাকরণ, সাহিত্য, রচনা এবং বোধপরীক্ষণ' },
  { id: 'computer_science', name: 'Computer Science', description: 'Algorithms, data structures, programming, and systems' },
  { id: 'ict', name: 'ICT', description: 'Digital systems, networking, databases, web technology, and cybersecurity' },
  { id: 'history', name: 'History', description: 'World civilizations, regional history, timelines, and historical analysis' },
  { id: 'geography', name: 'Geography', description: 'Earth systems, climate, maps, ecosystems, and human geography' },
  { id: 'general_science', name: 'General Science', description: 'Everyday scientific principles, energy, matter, and environment' },
  { id: 'general_knowledge', name: 'General Knowledge', description: 'Civic literacy, global facts, culture, and foundational awareness' }
];

const VALID_SUBJECTS = new Set<StudySubjectId>(STUDY_SUBJECTS.map((s) => s.id));
const VALID_ASSISTANT_MODES = new Set<StudyAssistantMode>([
  'ask',
  'step_by_step',
  'simple',
  'examples',
  'follow_up'
]);
const VALID_EXPLANATION_MODES = new Set<ExplanationMode>([
  'beginner',
  'detailed',
  'summary',
  'examples',
  'definitions',
  'important_points',
  'step_by_step',
  'comparison'
]);
const VALID_NOTES_MODES = new Set<NotesMode>([
  'topic',
  'from_document',
  'chapter_summary',
  'key_points',
  'revision'
]);
const VALID_QUIZ_TYPES = new Set<QuizQuestionType>([
  'multiple_choice',
  'true_false',
  'short_answer',
  'mixed'
]);
const VALID_DIFFICULTIES = new Set<StudyDifficulty>(['beginner', 'intermediate', 'advanced']);
const VALID_FLASHCARD_STATUSES = new Set<FlashcardStatus>(['new', 'revision', 'learned']);
const VALID_LANGUAGE_MODES = new Set<LanguageLearningMode>([
  'vocabulary',
  'grammar',
  'sentence_practice',
  'translation_assist',
  'reading',
  'writing',
  'conversation'
]);
const VALID_MATERIAL_TYPES = new Set<StudyMaterialType>([
  'question',
  'explanation',
  'notes',
  'language_lesson'
]);
const VALID_PLAN_TIMEFRAMES = new Set<StudyPlanTimeframe>(['daily', 'weekly']);

function assertObject(rawBody: unknown): Record<string, unknown> {
  if (!rawBody || typeof rawBody !== 'object' || Array.isArray(rawBody)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Request body must be a valid JSON object.');
  }
  return rawBody as Record<string, unknown>;
}

function validateProviderId(raw: unknown): RequestedProviderId {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'auto';
  const norm = raw.trim().toLowerCase();
  if (!VALID_PROVIDERS.has(norm)) {
    throw new AppHttpError(400, 'UNSUPPORTED_PROVIDER', `Unsupported provider: "${raw}".`);
  }
  return norm as RequestedProviderId;
}

function validateModelId(raw: unknown): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'general';
  return raw.trim().slice(0, 80);
}

function validateLanguage(raw: unknown, fallback = 'en'): string {
  if (typeof raw !== 'string' || raw.trim().length === 0) return fallback;
  const trimmed = raw.trim().slice(0, 32);
  const found = SUPPORTED_LANGUAGES.find((l) => l.code.toLowerCase() === trimmed.toLowerCase());
  return found ? found.code : trimmed;
}

function validateSubject(raw: unknown): StudySubjectId {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'general_science';
  const norm = raw.trim().toLowerCase().replace(/[\s-]+/g, '_') as StudySubjectId;
  if (!VALID_SUBJECTS.has(norm)) {
    throw new AppHttpError(400, 'INVALID_SUBJECT', `Unsupported study subject: "${raw}".`);
  }
  return norm;
}

function validateDifficulty(raw: unknown): StudyDifficulty {
  if (typeof raw !== 'string' || raw.trim().length === 0) return 'intermediate';
  const norm = raw.trim().toLowerCase() as StudyDifficulty;
  if (!VALID_DIFFICULTIES.has(norm)) {
    throw new AppHttpError(400, 'INVALID_DIFFICULTY', `Unsupported difficulty: "${raw}".`);
  }
  return norm;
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
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" exceeds maximum length of ${maxLen} characters.`);
  }
  return trimmed;
}

function optionalText(raw: unknown, field: string, maxLen: number): string {
  if (raw === undefined || raw === null) return '';
  if (typeof raw !== 'string') {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be a string.`);
  }
  const trimmed = raw.trim();
  if (trimmed.length > maxLen) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" exceeds maximum length of ${maxLen} characters.`);
  }
  return trimmed;
}

function optionalBoolean(raw: unknown, fallback: boolean): boolean {
  return typeof raw === 'boolean' ? raw : fallback;
}

function optionalBoundedInt(raw: unknown, field: string, min: number, max: number, fallback: number): number {
  if (raw === undefined || raw === null) return fallback;
  if (typeof raw !== 'number' || !Number.isFinite(raw) || !Number.isInteger(raw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be an integer.`);
  }
  if (raw < min || raw > max) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Field "${field}" must be between ${min} and ${max}.`);
  }
  return raw;
}

export interface ValidatedStudyAssistantInput {
  question: string;
  subject: StudySubjectId;
  mode: StudyAssistantMode;
  language: string;
  conversationContext: Array<{ role: 'user' | 'assistant'; content: string }>;
  saveToHistory: boolean;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyAssistantRequest(rawBody: unknown): ValidatedStudyAssistantInput {
  const b = assertObject(rawBody);
  const modeRaw = (typeof b.mode === 'string' ? b.mode.trim().toLowerCase() : 'ask') as StudyAssistantMode;
  if (!VALID_ASSISTANT_MODES.has(modeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported assistant mode: "${String(b.mode)}".`);
  }
  const ctx: Array<{ role: 'user' | 'assistant'; content: string }> = [];
  if (Array.isArray(b.conversationContext)) {
    for (const entry of b.conversationContext.slice(-8)) {
      if (entry && typeof entry === 'object' && !Array.isArray(entry)) {
        const rec = entry as Record<string, unknown>;
        const role = rec.role === 'assistant' ? 'assistant' : 'user';
        const content = typeof rec.content === 'string' ? rec.content.trim().slice(0, 2_000) : '';
        if (content) ctx.push({ role, content });
      }
    }
  }
  return {
    question: requireText(b.question, 'question', 2, 4_000),
    subject: validateSubject(b.subject),
    mode: modeRaw,
    language: validateLanguage(b.language, 'en'),
    conversationContext: ctx,
    saveToHistory: optionalBoolean(b.saveToHistory, true),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyExplainInput {
  topic: string;
  compareWithTopic: string;
  subject: StudySubjectId;
  mode: ExplanationMode;
  language: string;
  saveToHistory: boolean;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyExplainRequest(rawBody: unknown): ValidatedStudyExplainInput {
  const b = assertObject(rawBody);
  const modeRaw = (typeof b.mode === 'string' ? b.mode.trim().toLowerCase() : 'beginner') as ExplanationMode;
  if (!VALID_EXPLANATION_MODES.has(modeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported explanation mode: "${String(b.mode)}".`);
  }
  const compareWithTopic = optionalText(b.compareWithTopic, 'compareWithTopic', 500);
  if (modeRaw === 'comparison' && compareWithTopic.length < 2) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Please provide a second topic to compare against.');
  }
  return {
    topic: requireText(b.topic, 'topic', 2, 1_500),
    compareWithTopic,
    subject: validateSubject(b.subject),
    mode: modeRaw,
    language: validateLanguage(b.language, 'en'),
    saveToHistory: optionalBoolean(b.saveToHistory, true),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyNotesInput {
  topic: string;
  sourceText: string;
  sourceFileName: string;
  subject: StudySubjectId;
  mode: NotesMode;
  language: string;
  saveToHistory: boolean;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyNotesRequest(rawBody: unknown): ValidatedStudyNotesInput {
  const b = assertObject(rawBody);
  const modeRaw = (typeof b.mode === 'string' ? b.mode.trim().toLowerCase() : 'topic') as NotesMode;
  if (!VALID_NOTES_MODES.has(modeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported notes mode: "${String(b.mode)}".`);
  }
  const topic = optionalText(b.topic, 'topic', 1_500);
  const sourceText = optionalText(b.sourceText, 'sourceText', 45_000);
  if (topic.length < 2 && sourceText.length < 10) {
    throw new AppHttpError(
      400,
      'INVALID_REQUEST',
      'Provide a study topic (at least 2 chars) or chapter/document text (at least 10 chars).'
    );
  }
  return {
    topic: topic || 'Uploaded Document Notes',
    sourceText,
    sourceFileName: optionalText(b.sourceFileName, 'sourceFileName', 160),
    subject: validateSubject(b.subject),
    mode: modeRaw,
    language: validateLanguage(b.language, 'en'),
    saveToHistory: optionalBoolean(b.saveToHistory, true),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyQuizInput {
  topic: string;
  sourceNotes: string;
  subject: StudySubjectId;
  questionType: QuizQuestionType;
  difficulty: StudyDifficulty;
  questionCount: number;
  language: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyQuizRequest(rawBody: unknown): ValidatedStudyQuizInput {
  const b = assertObject(rawBody);
  const qTypeRaw = (
    typeof b.questionType === 'string' ? b.questionType.trim().toLowerCase() : 'multiple_choice'
  ) as QuizQuestionType;
  if (!VALID_QUIZ_TYPES.has(qTypeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported questionType: "${String(b.questionType)}".`);
  }
  return {
    topic: requireText(b.topic, 'topic', 2, 1_500),
    sourceNotes: optionalText(b.sourceNotes, 'sourceNotes', 16_000),
    subject: validateSubject(b.subject),
    questionType: qTypeRaw,
    difficulty: validateDifficulty(b.difficulty),
    questionCount: optionalBoundedInt(b.questionCount, 'questionCount', 1, 15, 5),
    language: validateLanguage(b.language, 'en'),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyFlashcardsInput {
  topic: string;
  notesContent: string;
  subject: StudySubjectId;
  cardCount: number;
  language: string;
  saveDeck: boolean;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyFlashcardsRequest(rawBody: unknown): ValidatedStudyFlashcardsInput {
  const b = assertObject(rawBody);
  const topic = optionalText(b.topic, 'topic', 1_500);
  const notesContent = optionalText(b.notesContent, 'notesContent', 25_000);
  if (topic.length < 2 && notesContent.length < 10) {
    throw new AppHttpError(
      400,
      'INVALID_REQUEST',
      'Provide a flashcard topic or study notes to generate flashcards.'
    );
  }
  return {
    topic: topic || 'Study Notes Flashcards',
    notesContent,
    subject: validateSubject(b.subject),
    cardCount: optionalBoundedInt(b.cardCount, 'cardCount', 3, 20, 6),
    language: validateLanguage(b.language, 'en'),
    saveDeck: optionalBoolean(b.saveDeck, true),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyPracticeInput {
  topic: string;
  subject: StudySubjectId;
  difficulty: StudyDifficulty;
  questionCount: number;
  language: string;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyPracticeRequest(rawBody: unknown): ValidatedStudyPracticeInput {
  const b = assertObject(rawBody);
  return {
    topic: requireText(b.topic, 'topic', 2, 1_500),
    subject: validateSubject(b.subject),
    difficulty: validateDifficulty(b.difficulty),
    questionCount: optionalBoundedInt(b.questionCount, 'questionCount', 1, 10, 4),
    language: validateLanguage(b.language, 'en'),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedPracticeCheckInput {
  question: string;
  expectedAnswer: string;
  userAnswer: string;
  subject: StudySubjectId;
  language: string;
  provider: RequestedProviderId;
  model: string;
}

export function validatePracticeCheckRequest(rawBody: unknown): ValidatedPracticeCheckInput {
  const b = assertObject(rawBody);
  return {
    question: requireText(b.question, 'question', 2, 2_000),
    expectedAnswer: optionalText(b.expectedAnswer, 'expectedAnswer', 2_000),
    userAnswer: requireText(b.userAnswer, 'userAnswer', 1, 3_000),
    subject: validateSubject(b.subject),
    language: validateLanguage(b.language, 'en'),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedStudyLanguageInput {
  mode: LanguageLearningMode;
  targetLanguage: string;
  nativeLanguage: string;
  topicOrText: string;
  userAttempt: string;
  level: StudyDifficulty;
  saveToHistory: boolean;
  provider: RequestedProviderId;
  model: string;
}

export function validateStudyLanguageRequest(rawBody: unknown): ValidatedStudyLanguageInput {
  const b = assertObject(rawBody);
  const modeRaw = (
    typeof b.mode === 'string' ? b.mode.trim().toLowerCase() : 'vocabulary'
  ) as LanguageLearningMode;
  if (!VALID_LANGUAGE_MODES.has(modeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported language learning mode: "${String(b.mode)}".`);
  }
  return {
    mode: modeRaw,
    targetLanguage: validateLanguage(b.targetLanguage, 'en'),
    nativeLanguage: validateLanguage(b.nativeLanguage, 'en'),
    topicOrText: requireText(b.topicOrText, 'topicOrText', 2, 3_000),
    userAttempt: optionalText(b.userAttempt, 'userAttempt', 3_000),
    level: validateDifficulty(b.level),
    saveToHistory: optionalBoolean(b.saveToHistory, false),
    provider: validateProviderId(b.provider),
    model: validateModelId(b.model)
  };
}

export interface ValidatedSaveMaterialInput {
  materialType: StudyMaterialType;
  subject: StudySubjectId;
  title: string;
  content: string;
  language: string;
  isBookmarked: boolean;
  sourceFileName?: string;
}

export function validateSaveMaterialRequest(rawBody: unknown): ValidatedSaveMaterialInput {
  const b = assertObject(rawBody);
  const typeRaw = (
    typeof b.materialType === 'string' ? b.materialType.trim().toLowerCase() : 'notes'
  ) as StudyMaterialType;
  if (!VALID_MATERIAL_TYPES.has(typeRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported materialType: "${String(b.materialType)}".`);
  }
  const sourceFileName = optionalText(b.sourceFileName, 'sourceFileName', 160);
  return {
    materialType: typeRaw,
    subject: validateSubject(b.subject),
    title: requireText(b.title, 'title', 1, 200),
    content: requireText(b.content, 'content', 1, 50_000),
    language: validateLanguage(b.language, 'en'),
    isBookmarked: optionalBoolean(b.isBookmarked, false),
    sourceFileName: sourceFileName || undefined
  };
}

export interface ValidatedUpdateMaterialInput {
  title?: string;
  content?: string;
  subject?: StudySubjectId;
  isBookmarked?: boolean;
}

export function validateUpdateMaterialRequest(rawBody: unknown): ValidatedUpdateMaterialInput {
  const b = assertObject(rawBody);
  const patch: ValidatedUpdateMaterialInput = {};
  if (b.title !== undefined) patch.title = requireText(b.title, 'title', 1, 200);
  if (b.content !== undefined) patch.content = requireText(b.content, 'content', 1, 50_000);
  if (b.subject !== undefined) patch.subject = validateSubject(b.subject);
  if (b.isBookmarked !== undefined) {
    if (typeof b.isBookmarked !== 'boolean') {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Field "isBookmarked" must be a boolean.');
    }
    patch.isBookmarked = b.isBookmarked;
  }
  if (Object.keys(patch).length === 0) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'At least one update field must be provided.');
  }
  return patch;
}

export interface ValidatedSaveFlashcardDeckInput {
  title: string;
  topic: string;
  subject: StudySubjectId;
  language: string;
  cards: Array<{ id: string; front: string; back: string; hint: string; status: FlashcardStatus }>;
}

export function validateSaveFlashcardDeckRequest(rawBody: unknown): ValidatedSaveFlashcardDeckInput {
  const b = assertObject(rawBody);
  if (!Array.isArray(b.cards) || b.cards.length === 0 || b.cards.length > 50) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Flashcard deck must contain between 1 and 50 cards.');
  }
  const cards = b.cards.map((rawCard, idx) => {
    const c = assertObject(rawCard);
    const rawStatus = (typeof c.status === 'string' ? c.status.trim().toLowerCase() : 'new') as FlashcardStatus;
    if (!VALID_FLASHCARD_STATUSES.has(rawStatus)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', `Invalid flashcard status at index ${idx}.`);
    }
    return {
      id: optionalText(c.id, 'card.id', 80) || `card_${idx + 1}`,
      front: requireText(c.front, 'card.front', 1, 1_000),
      back: requireText(c.back, 'card.back', 1, 2_000),
      hint: optionalText(c.hint, 'card.hint', 500),
      status: rawStatus
    };
  });
  return {
    title: requireText(b.title, 'title', 1, 200),
    topic: optionalText(b.topic, 'topic', 300) || requireText(b.title, 'title', 1, 200),
    subject: validateSubject(b.subject),
    language: validateLanguage(b.language, 'en'),
    cards
  };
}

export interface ValidatedUpdateFlashcardDeckInput {
  title?: string;
  cards?: Array<{ id: string; front: string; back: string; hint: string; status: FlashcardStatus }>;
}

export function validateUpdateFlashcardDeckRequest(rawBody: unknown): ValidatedUpdateFlashcardDeckInput {
  const b = assertObject(rawBody);
  const patch: ValidatedUpdateFlashcardDeckInput = {};
  if (b.title !== undefined) patch.title = requireText(b.title, 'title', 1, 200);
  if (b.cards !== undefined) {
    if (!Array.isArray(b.cards) || b.cards.length === 0 || b.cards.length > 50) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Cards array must have between 1 and 50 cards.');
    }
    patch.cards = b.cards.map((rawCard, idx) => {
      const c = assertObject(rawCard);
      const rawStatus = (typeof c.status === 'string' ? c.status.trim().toLowerCase() : 'new') as FlashcardStatus;
      if (!VALID_FLASHCARD_STATUSES.has(rawStatus)) {
        throw new AppHttpError(400, 'INVALID_REQUEST', `Invalid flashcard status at index ${idx}.`);
      }
      return {
        id: optionalText(c.id, 'card.id', 80) || `card_${idx + 1}`,
        front: requireText(c.front, 'card.front', 1, 1_000),
        back: requireText(c.back, 'card.back', 1, 2_000),
        hint: optionalText(c.hint, 'card.hint', 500),
        status: rawStatus
      };
    });
  }
  if (Object.keys(patch).length === 0) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Provide at least title or cards to update.');
  }
  return patch;
}

export interface ValidatedSaveQuizAttemptInput {
  title: string;
  topic: string;
  subject: StudySubjectId;
  difficulty: StudyDifficulty;
  totalQuestions: number;
  correctCount: number;
  incorrectQuestions: Array<{
    prompt: string;
    userAnswer: string;
    correctAnswer: string;
    explanation: string;
  }>;
}

export function validateSaveQuizAttemptRequest(rawBody: unknown): ValidatedSaveQuizAttemptInput {
  const b = assertObject(rawBody);
  const totalQuestions = optionalBoundedInt(b.totalQuestions, 'totalQuestions', 1, 50, 1);
  const correctCount = optionalBoundedInt(b.correctCount, 'correctCount', 0, totalQuestions, 0);
  const incorrectQuestions: ValidatedSaveQuizAttemptInput['incorrectQuestions'] = [];
  if (Array.isArray(b.incorrectQuestions)) {
    for (const rawItem of b.incorrectQuestions.slice(0, 50)) {
      const item = assertObject(rawItem);
      incorrectQuestions.push({
        prompt: requireText(item.prompt, 'incorrectQuestions.prompt', 1, 1_000),
        userAnswer: optionalText(item.userAnswer, 'incorrectQuestions.userAnswer', 1_000),
        correctAnswer: requireText(item.correctAnswer, 'incorrectQuestions.correctAnswer', 1, 1_000),
        explanation: optionalText(item.explanation, 'incorrectQuestions.explanation', 2_000)
      });
    }
  }
  return {
    title: requireText(b.title, 'title', 1, 200),
    topic: optionalText(b.topic, 'topic', 300) || requireText(b.title, 'title', 1, 200),
    subject: validateSubject(b.subject),
    difficulty: validateDifficulty(b.difficulty),
    totalQuestions,
    correctCount,
    incorrectQuestions
  };
}

export interface ValidatedSavePlanInput {
  goalTitle: string;
  subject: StudySubjectId;
  timeframe: StudyPlanTimeframe;
  targetDate: string;
  notes: string;
  tasks: Array<{ id: string; title: string; isCompleted: boolean }>;
}

export function validateSavePlanRequest(rawBody: unknown): ValidatedSavePlanInput {
  const b = assertObject(rawBody);
  const tfRaw = (typeof b.timeframe === 'string' ? b.timeframe.trim().toLowerCase() : 'daily') as StudyPlanTimeframe;
  if (!VALID_PLAN_TIMEFRAMES.has(tfRaw)) {
    throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported plan timeframe: "${String(b.timeframe)}".`);
  }
  const tasksRaw = Array.isArray(b.tasks) ? b.tasks : [];
  if (tasksRaw.length > 30) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'Study plan supports up to 30 tasks.');
  }
  const tasks = tasksRaw.map((rawTask, idx) => {
    const t = assertObject(rawTask);
    return {
      id: optionalText(t.id, 'task.id', 80) || `task_${idx + 1}`,
      title: requireText(t.title, 'task.title', 1, 300),
      isCompleted: optionalBoolean(t.isCompleted, false)
    };
  });
  return {
    goalTitle: requireText(b.goalTitle, 'goalTitle', 1, 200),
    subject: validateSubject(b.subject),
    timeframe: tfRaw,
    targetDate: requireText(b.targetDate, 'targetDate', 4, 40),
    notes: optionalText(b.notes, 'notes', 2_000),
    tasks
  };
}

export interface ValidatedUpdatePlanInput {
  goalTitle?: string;
  subject?: StudySubjectId;
  timeframe?: StudyPlanTimeframe;
  targetDate?: string;
  notes?: string;
  tasks?: Array<{ id: string; title: string; isCompleted: boolean }>;
}

export function validateUpdatePlanRequest(rawBody: unknown): ValidatedUpdatePlanInput {
  const b = assertObject(rawBody);
  const patch: ValidatedUpdatePlanInput = {};
  if (b.goalTitle !== undefined) patch.goalTitle = requireText(b.goalTitle, 'goalTitle', 1, 200);
  if (b.subject !== undefined) patch.subject = validateSubject(b.subject);
  if (b.timeframe !== undefined) {
    const tfRaw = (typeof b.timeframe === 'string' ? b.timeframe.trim().toLowerCase() : '') as StudyPlanTimeframe;
    if (!VALID_PLAN_TIMEFRAMES.has(tfRaw)) {
      throw new AppHttpError(400, 'INVALID_REQUEST', `Unsupported plan timeframe: "${String(b.timeframe)}".`);
    }
    patch.timeframe = tfRaw;
  }
  if (b.targetDate !== undefined) patch.targetDate = requireText(b.targetDate, 'targetDate', 4, 40);
  if (b.notes !== undefined) patch.notes = optionalText(b.notes, 'notes', 2_000);
  if (b.tasks !== undefined) {
    if (!Array.isArray(b.tasks) || b.tasks.length > 30) {
      throw new AppHttpError(400, 'INVALID_REQUEST', 'Study plan tasks must be an array of at most 30 items.');
    }
    patch.tasks = b.tasks.map((rawTask, idx) => {
      const t = assertObject(rawTask);
      return {
        id: optionalText(t.id, 'task.id', 80) || `task_${idx + 1}`,
        title: requireText(t.title, 'task.title', 1, 300),
        isCompleted: optionalBoolean(t.isCompleted, false)
      };
    });
  }
  if (Object.keys(patch).length === 0) {
    throw new AppHttpError(400, 'INVALID_REQUEST', 'At least one study plan field must be updated.');
  }
  return patch;
}
