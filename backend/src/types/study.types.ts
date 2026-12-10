import type { ProviderId } from './api.types.ts';
import type { SupportedLanguageEntry } from '../utils/validation.ts';

export type StudySubjectId =
  | 'mathematics'
  | 'physics'
  | 'chemistry'
  | 'biology'
  | 'english'
  | 'bengali'
  | 'computer_science'
  | 'ict'
  | 'history'
  | 'geography'
  | 'general_science'
  | 'general_knowledge';

export type StudyAssistantMode = 'ask' | 'step_by_step' | 'simple' | 'examples' | 'follow_up';

export type ExplanationMode =
  | 'beginner'
  | 'detailed'
  | 'summary'
  | 'examples'
  | 'definitions'
  | 'important_points'
  | 'step_by_step'
  | 'comparison';

export type NotesMode = 'topic' | 'from_document' | 'chapter_summary' | 'key_points' | 'revision';

export type QuizQuestionType = 'multiple_choice' | 'true_false' | 'short_answer' | 'mixed';

export type StudyDifficulty = 'beginner' | 'intermediate' | 'advanced';

export type FlashcardStatus = 'new' | 'revision' | 'learned';

export type LanguageLearningMode =
  | 'vocabulary'
  | 'grammar'
  | 'sentence_practice'
  | 'translation_assist'
  | 'reading'
  | 'writing'
  | 'conversation';

export type StudyMaterialType = 'question' | 'explanation' | 'notes' | 'language_lesson';

export type StudyPlanTimeframe = 'daily' | 'weekly';

export interface StudySubjectDescriptor {
  id: StudySubjectId;
  name: string;
  description: string;
}

export interface StudyCapabilitiesResponse {
  success: true;
  aiStudyAvailable: boolean;
  supportedLanguages: SupportedLanguageEntry[];
  supportedSubjects: StudySubjectDescriptor[];
  limitationsNote: string;
  honestyNotices: {
    aiStudyDisclaimer: string;
    progressDisclaimer: string;
    pronunciationNotice: string;
  };
}

export interface StudyAssistantResponse {
  success: true;
  mode: StudyAssistantMode;
  subject: StudySubjectId;
  title: string;
  answer: string;
  steps: string[];
  examples: string[];
  keyTakeaways: string[];
  followUpSuggestions: string[];
  language: string;
  provider: ProviderId;
  model: string;
  savedMaterialId?: string;
  createdAt: string;
}

export interface StudyExplanationResponse {
  success: true;
  mode: ExplanationMode;
  subject: StudySubjectId;
  topic: string;
  compareWithTopic: string;
  title: string;
  explanation: string;
  definitions: string[];
  importantPoints: string[];
  steps: string[];
  examples: string[];
  comparisonPoints: string[];
  language: string;
  provider: ProviderId;
  model: string;
  savedMaterialId?: string;
  createdAt: string;
}

export interface StudyNotesResponse {
  success: true;
  mode: NotesMode;
  subject: StudySubjectId;
  title: string;
  content: string;
  keyPoints: string[];
  revisionBullets: string[];
  definitions: string[];
  sourceFileName?: string;
  language: string;
  provider: ProviderId;
  model: string;
  savedMaterialId?: string;
  createdAt: string;
}

export interface StudyQuizQuestionDto {
  id: string;
  type: 'multiple_choice' | 'true_false' | 'short_answer';
  prompt: string;
  options: string[];
  correctAnswer: string;
  acceptableAnswers: string[];
  explanation: string;
}

export interface StudyQuizResponse {
  success: true;
  quizId: string;
  title: string;
  topic: string;
  subject: StudySubjectId;
  questionType: QuizQuestionType;
  difficulty: StudyDifficulty;
  language: string;
  questions: StudyQuizQuestionDto[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface StudyFlashcardDto {
  id: string;
  front: string;
  back: string;
  hint: string;
  status: FlashcardStatus;
}

export interface StudyFlashcardDeckDto {
  id: string;
  userId: string;
  title: string;
  topic: string;
  subject: StudySubjectId;
  language: string;
  cards: StudyFlashcardDto[];
  provider?: ProviderId;
  model?: string;
  createdAt: string;
  updatedAt: string;
}

export interface StudyFlashcardsGenerateResponse {
  success: true;
  deckId: string;
  title: string;
  topic: string;
  subject: StudySubjectId;
  language: string;
  cards: StudyFlashcardDto[];
  provider: ProviderId;
  model: string;
  savedDeckId?: string;
  createdAt: string;
}

export interface StudyPracticeQuestionDto {
  id: string;
  prompt: string;
  hint: string;
  steps: string[];
  expectedAnswer: string;
  explanation: string;
}

export interface StudyPracticeGenerateResponse {
  success: true;
  topic: string;
  subject: StudySubjectId;
  difficulty: StudyDifficulty;
  language: string;
  questions: StudyPracticeQuestionDto[];
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface StudyPracticeCheckResponse {
  success: true;
  isCorrect: boolean;
  feedback: string;
  stepByStepExplanation: string[];
  keyMistake: string;
  provider: ProviderId;
  model: string;
  createdAt: string;
}

export interface LanguageVocabularyItemDto {
  term: string;
  pronunciation: string;
  meaning: string;
  exampleSentence: string;
  translatedSentence: string;
}

export interface StudyLanguageResponse {
  success: true;
  mode: LanguageLearningMode;
  targetLanguage: string;
  nativeLanguage: string;
  title: string;
  lessonText: string;
  vocabularyItems: LanguageVocabularyItemDto[];
  grammarRules: string[];
  practicePrompts: string[];
  correctedText: string;
  feedback: string;
  provider: ProviderId;
  model: string;
  savedMaterialId?: string;
  createdAt: string;
}

export interface StudyMaterialDto {
  id: string;
  userId: string;
  materialType: StudyMaterialType;
  subject: StudySubjectId;
  title: string;
  content: string;
  language: string;
  isBookmarked: boolean;
  sourceFileName?: string;
  provider?: ProviderId;
  model?: string;
  createdAt: string;
  updatedAt: string;
}

export interface StudyQuizAttemptDto {
  id: string;
  userId: string;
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
  createdAt: string;
}

export interface StudyPlanTaskDto {
  id: string;
  title: string;
  isCompleted: boolean;
}

export interface StudyPlanDto {
  id: string;
  userId: string;
  goalTitle: string;
  subject: StudySubjectId;
  timeframe: StudyPlanTimeframe;
  targetDate: string;
  notes: string;
  tasks: StudyPlanTaskDto[];
  createdAt: string;
  updatedAt: string;
}
