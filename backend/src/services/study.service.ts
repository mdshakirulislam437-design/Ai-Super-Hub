import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type {
  AuthenticatedUser,
  ChatContextMessage,
  ProviderId,
  RequestedProviderId
} from '../types/api.types.ts';
import type {
  LanguageVocabularyItemDto,
  StudyAssistantResponse,
  StudyCapabilitiesResponse,
  StudyExplanationResponse,
  StudyFlashcardDeckDto,
  StudyFlashcardDto,
  StudyFlashcardsGenerateResponse,
  StudyLanguageResponse,
  StudyMaterialDto,
  StudyMaterialType,
  StudyNotesResponse,
  StudyPlanDto,
  StudyPracticeCheckResponse,
  StudyPracticeGenerateResponse,
  StudyPracticeQuestionDto,
  StudyQuizAttemptDto,
  StudyQuizQuestionDto,
  StudyQuizResponse,
  StudySubjectId
} from '../types/study.types.ts';
import { AppHttpError, buildMultilingualSystemInstruction, SUPPORTED_LANGUAGES } from '../utils/validation.ts';
import {
  STUDY_SUBJECTS,
  type ValidatedPracticeCheckInput,
  type ValidatedSaveFlashcardDeckInput,
  type ValidatedSaveMaterialInput,
  type ValidatedSavePlanInput,
  type ValidatedSaveQuizAttemptInput,
  type ValidatedStudyAssistantInput,
  type ValidatedStudyExplainInput,
  type ValidatedStudyFlashcardsInput,
  type ValidatedStudyLanguageInput,
  type ValidatedStudyNotesInput,
  type ValidatedStudyPracticeInput,
  type ValidatedStudyQuizInput,
  type ValidatedUpdateFlashcardDeckInput,
  type ValidatedUpdateMaterialInput,
  type ValidatedUpdatePlanInput
} from '../utils/studyValidation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { ListStudyMaterialsOptions, StudyStore } from './study.store.ts';

const AI_STUDY_DISCLAIMER =
  'AI Study & Learning Studio generates educational assistance from configured AI providers. Verify formulas, dates, and syllabus requirements with your textbook or teacher.';
const PROGRESS_DISCLAIMER =
  'Progress statistics reflect your activity inside AI Super Hub only and do not represent official academic grades or mastery certification.';
const PRONUNCIATION_NOTICE =
  'Spoken pronunciation requires an active device Text-to-Speech voice pack for the chosen language.';

const STUDY_BASE_SYSTEM_RULES = [
  'CRITICAL AI STUDY & LEARNING STUDIO RULES:',
  '1. Return ONLY valid JSON matching the requested schema. Do not wrap JSON in commentary outside the object.',
  '2. Keep explanations accurate, age-appropriate, encouraging, and clearly structured for learners.',
  '3. Never fabricate citations, official grades, or false claims about academic performance.',
  '4. Always respond in the requested explanation/learning language clearly.'
].join('\n');

export class StudyService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: StudyStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: StudyStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): StudyCapabilitiesResponse {
    const aiStudyAvailable = this.providers.some((p) => p.isConfigured());
    return {
      success: true,
      aiStudyAvailable,
      supportedLanguages: SUPPORTED_LANGUAGES.filter((l) => l.code !== 'auto'),
      supportedSubjects: STUDY_SUBJECTS,
      limitationsNote: aiStudyAvailable
        ? 'Backend AI Study providers are connected for tutoring, explanations, notes, quizzes, flashcards, practice, and language learning.'
        : 'No AI provider key is configured on the server. Saved Notes editing, Flashcard review, Study Planner, History, and Bookmarks work offline; live AI study generation requires a configured backend key.',
      honestyNotices: {
        aiStudyDisclaimer: AI_STUDY_DISCLAIMER,
        progressDisclaimer: PROGRESS_DISCLAIMER,
        pronunciationNotice: PRONUNCIATION_NOTICE
      }
    };
  }

  async askAssistant(
    input: ValidatedStudyAssistantInput,
    user: AuthenticatedUser
  ): Promise<StudyAssistantResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Respond with JSON: {"title": string, "answer": string, "steps": string[], "examples": string[], "keyTakeaways": string[], "followUpSuggestions": string[]}.'
    ].join('\n\n');

    const modeInstruction =
      input.mode === 'step_by_step'
        ? 'Provide a clear numbered step-by-step educational walkthrough.'
        : input.mode === 'simple'
          ? 'Explain in simple, friendly everyday language suitable for a beginner.'
          : input.mode === 'examples'
            ? 'Emphasize concrete worked examples that illustrate the concept.'
            : input.mode === 'follow_up'
              ? 'Answer this follow-up question building on the previous study context.'
              : 'Give a helpful, clear educational answer with steps, examples, and key takeaways.';

    const userPrompt = [
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Mode: ${input.mode} (${modeInstruction})`,
      `Question: ${input.question}`
    ].join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.language,
      user,
      systemPrompt,
      userPrompt,
      input.conversationContext
    );

    const title = this.asString(ai.json.title) || input.question.slice(0, 90);
    const answer = this.resolveMainText(ai.json.answer ?? ai.json.content, ai.rawText);
    const now = new Date().toISOString();

    const savedMaterialId = input.saveToHistory
      ? await this.persistMaterial({
          userId: user.uid,
          materialType: 'question',
          subject: input.subject,
          title,
          content: answer,
          language: input.language,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      mode: input.mode,
      subject: input.subject,
      title,
      answer,
      steps: this.asStringArray(ai.json.steps),
      examples: this.asStringArray(ai.json.examples),
      keyTakeaways: this.asStringArray(ai.json.keyTakeaways),
      followUpSuggestions: this.asStringArray(ai.json.followUpSuggestions),
      language: input.language,
      provider: ai.providerId,
      model: ai.modelId,
      savedMaterialId,
      createdAt: now
    };
  }

  async explainTopic(
    input: ValidatedStudyExplainInput,
    user: AuthenticatedUser
  ): Promise<StudyExplanationResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Respond with JSON: {"title": string, "explanation": string, "definitions": string[], "importantPoints": string[], "steps": string[], "examples": string[], "comparisonPoints": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Explanation Studio`,
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Explanation Mode: ${input.mode}`,
      `Topic: ${input.topic}`,
      input.compareWithTopic ? `Compare With Topic: ${input.compareWithTopic}` : '',
      'Tailor sections appropriately (beginner clarity, detailed breakdown, concise summary, real-world examples, definitions, important points, step-by-step solution, or side-by-side comparison points).'
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.topic;
    const explanation = this.resolveMainText(ai.json.explanation ?? ai.json.content, ai.rawText);
    const now = new Date().toISOString();

    const savedMaterialId = input.saveToHistory
      ? await this.persistMaterial({
          userId: user.uid,
          materialType: 'explanation',
          subject: input.subject,
          title,
          content: explanation,
          language: input.language,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      mode: input.mode,
      subject: input.subject,
      topic: input.topic,
      compareWithTopic: input.compareWithTopic,
      title,
      explanation,
      definitions: this.asStringArray(ai.json.definitions),
      importantPoints: this.asStringArray(ai.json.importantPoints),
      steps: this.asStringArray(ai.json.steps),
      examples: this.asStringArray(ai.json.examples),
      comparisonPoints: this.asStringArray(ai.json.comparisonPoints),
      language: input.language,
      provider: ai.providerId,
      model: ai.modelId,
      savedMaterialId,
      createdAt: now
    };
  }

  async generateNotes(
    input: ValidatedStudyNotesInput,
    user: AuthenticatedUser
  ): Promise<StudyNotesResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'When source document text is provided, base the notes faithfully on the provided source text without inventing external claims.',
      'Respond with JSON: {"title": string, "content": string, "keyPoints": string[], "revisionBullets": string[], "definitions": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Notes Generator`,
      `Mode: ${input.mode}`,
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Topic: ${input.topic}`,
      input.sourceFileName ? `Source File: ${input.sourceFileName}` : '',
      input.sourceText ? `Source Material:\n${input.sourceText}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const title = this.asString(ai.json.title) || input.topic;
    const content = this.resolveMainText(ai.json.content, ai.rawText);
    const now = new Date().toISOString();

    const savedMaterialId = input.saveToHistory
      ? await this.persistMaterial({
          userId: user.uid,
          materialType: 'notes',
          subject: input.subject,
          title,
          content,
          language: input.language,
          sourceFileName: input.sourceFileName || undefined,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      mode: input.mode,
      subject: input.subject,
      title,
      content,
      keyPoints: this.asStringArray(ai.json.keyPoints),
      revisionBullets: this.asStringArray(ai.json.revisionBullets),
      definitions: this.asStringArray(ai.json.definitions),
      sourceFileName: input.sourceFileName || undefined,
      language: input.language,
      provider: ai.providerId,
      model: ai.modelId,
      savedMaterialId,
      createdAt: now
    };
  }

  async generateQuiz(
    input: ValidatedStudyQuizInput,
    user: AuthenticatedUser
  ): Promise<StudyQuizResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Respond with JSON: {"title": string, "questions": [{"id": string, "type": "multiple_choice"|"true_false"|"short_answer", "prompt": string, "options": string[], "correctAnswer": string, "acceptableAnswers": string[], "explanation": string}]}.',
      'For multiple_choice provide exactly 4 distinct options and set correctAnswer to one of those exact option strings. For true_false provide ["True","False"].'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Quiz Generator`,
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Topic: ${input.topic}`,
      `Question Type: ${input.questionType}`,
      `Difficulty: ${input.difficulty}`,
      `Question Count: ${input.questionCount}`,
      input.sourceNotes ? `Reference Notes:\n${input.sourceNotes}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const questions = this.parseQuizQuestions(ai.json.questions, input.questionType);
    if (questions.length === 0) {
      throw new AppHttpError(502, 'INVALID_QUIZ_OUTPUT', 'AI provider did not return valid quiz questions.');
    }

    const now = new Date().toISOString();
    return {
      success: true,
      quizId: `quiz_${randomUUID().replace(/-/g, '').slice(0, 12)}`,
      title: this.asString(ai.json.title) || `${input.topic} Quiz`,
      topic: input.topic,
      subject: input.subject,
      questionType: input.questionType,
      difficulty: input.difficulty,
      language: input.language,
      questions: questions.slice(0, input.questionCount),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async generateFlashcards(
    input: ValidatedStudyFlashcardsInput,
    user: AuthenticatedUser
  ): Promise<StudyFlashcardsGenerateResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Respond with JSON: {"title": string, "cards": [{"id": string, "front": string, "back": string, "hint": string}]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Flashcards`,
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Topic: ${input.topic}`,
      `Card Count: ${input.cardCount}`,
      input.notesContent ? `Study Notes:\n${input.notesContent}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const cards = this.parseFlashcards(ai.json.cards);
    if (cards.length === 0) {
      throw new AppHttpError(502, 'INVALID_FLASHCARDS_OUTPUT', 'AI provider did not return valid flashcards.');
    }

    const now = new Date().toISOString();
    const deckId = `deck_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    const title = this.asString(ai.json.title) || `${input.topic} Flashcards`;

    let savedDeckId: string | undefined;
    if (input.saveDeck) {
      const savedDeck = await this.store.saveDeck({
        id: deckId,
        userId: user.uid,
        title,
        topic: input.topic,
        subject: input.subject,
        language: input.language,
        cards,
        provider: ai.providerId,
        model: ai.modelId,
        createdAt: now,
        updatedAt: now
      });
      savedDeckId = savedDeck.id;
    }

    return {
      success: true,
      deckId,
      title,
      topic: input.topic,
      subject: input.subject,
      language: input.language,
      cards,
      provider: ai.providerId,
      model: ai.modelId,
      savedDeckId,
      createdAt: now
    };
  }

  async generatePracticeQuestions(
    input: ValidatedStudyPracticeInput,
    user: AuthenticatedUser
  ): Promise<StudyPracticeGenerateResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Respond with JSON: {"questions": [{"id": string, "prompt": string, "hint": string, "steps": string[], "expectedAnswer": string, "explanation": string}]}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: Topic-Based Practice Questions`,
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Topic: ${input.topic}`,
      `Difficulty: ${input.difficulty}`,
      `Count: ${input.questionCount}`
    ].join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const questions = this.parsePracticeQuestions(ai.json.questions);
    if (questions.length === 0) {
      throw new AppHttpError(502, 'INVALID_PRACTICE_OUTPUT', 'AI provider did not return valid practice questions.');
    }

    return {
      success: true,
      topic: input.topic,
      subject: input.subject,
      difficulty: input.difficulty,
      language: input.language,
      questions: questions.slice(0, input.questionCount),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  async checkPracticeAnswer(
    input: ValidatedPracticeCheckInput,
    user: AuthenticatedUser
  ): Promise<StudyPracticeCheckResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.language).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      'Evaluate the student answer objectively and kindly without making claims about overall grades.',
      'Respond with JSON: {"isCorrect": boolean, "feedback": string, "stepByStepExplanation": string[], "keyMistake": string}.'
    ].join('\n\n');

    const userPrompt = [
      `Subject: ${this.subjectLabel(input.subject)}`,
      `Question: ${input.question}`,
      input.expectedAnswer ? `Reference Expected Answer: ${input.expectedAnswer}` : '',
      `Student Answer: ${input.userAnswer}`
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.language, user, systemPrompt, userPrompt);
    const isCorrect = typeof ai.json.isCorrect === 'boolean' ? ai.json.isCorrect : false;
    const feedback = this.resolveMainText(ai.json.feedback ?? ai.json.content, ai.rawText);

    return {
      success: true,
      isCorrect,
      feedback,
      stepByStepExplanation: this.asStringArray(ai.json.stepByStepExplanation),
      keyMistake: this.asString(ai.json.keyMistake),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: new Date().toISOString()
    };
  }

  async runLanguageLearning(
    input: ValidatedStudyLanguageInput,
    user: AuthenticatedUser
  ): Promise<StudyLanguageResponse> {
    const langDirective = buildMultilingualSystemInstruction(input.nativeLanguage).systemInstruction;
    const systemPrompt = [
      STUDY_BASE_SYSTEM_RULES,
      langDirective,
      `Help the learner practice target language "${input.targetLanguage}" with explanations in "${input.nativeLanguage}".`,
      'Respond with JSON: {"title": string, "lessonText": string, "vocabularyItems": [{"term": string, "pronunciation": string, "meaning": string, "exampleSentence": string, "translatedSentence": string}], "grammarRules": string[], "practicePrompts": string[], "correctedText": string, "feedback": string}.'
    ].join('\n\n');

    const userPrompt = [
      `Tool: AI Language Learning`,
      `Mode: ${input.mode}`,
      `Target Language: ${input.targetLanguage}`,
      `Explanation Language: ${input.nativeLanguage}`,
      `Level: ${input.level}`,
      `Topic or Input: ${input.topicOrText}`,
      input.userAttempt ? `Learner Attempt: ${input.userAttempt}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.nativeLanguage,
      user,
      systemPrompt,
      userPrompt
    );
    const title = this.asString(ai.json.title) || `${input.targetLanguage.toUpperCase()} · ${input.mode}`;
    const lessonText = this.resolveMainText(ai.json.lessonText ?? ai.json.content, ai.rawText);
    const now = new Date().toISOString();

    const savedMaterialId = input.saveToHistory
      ? await this.persistMaterial({
          userId: user.uid,
          materialType: 'language_lesson',
          subject: 'english',
          title,
          content: lessonText,
          language: input.targetLanguage,
          provider: ai.providerId,
          model: ai.modelId,
          now
        })
      : undefined;

    return {
      success: true,
      mode: input.mode,
      targetLanguage: input.targetLanguage,
      nativeLanguage: input.nativeLanguage,
      title,
      lessonText,
      vocabularyItems: this.parseVocabularyItems(ai.json.vocabularyItems),
      grammarRules: this.asStringArray(ai.json.grammarRules),
      practicePrompts: this.asStringArray(ai.json.practicePrompts),
      correctedText: this.asString(ai.json.correctedText),
      feedback: this.asString(ai.json.feedback),
      provider: ai.providerId,
      model: ai.modelId,
      savedMaterialId,
      createdAt: now
    };
  }

  // CRUD for materials, flashcard decks, quiz attempts, and plans
  async listMaterials(user: AuthenticatedUser, options: ListStudyMaterialsOptions): Promise<StudyMaterialDto[]> {
    return this.store.listMaterials(user.uid, options);
  }

  async saveMaterial(input: ValidatedSaveMaterialInput, user: AuthenticatedUser): Promise<StudyMaterialDto> {
    const now = new Date().toISOString();
    const id = `mat_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveMaterial({
      id,
      userId: user.uid,
      materialType: input.materialType,
      subject: input.subject,
      title: input.title,
      content: input.content,
      language: input.language,
      isBookmarked: input.isBookmarked,
      sourceFileName: input.sourceFileName,
      createdAt: now,
      updatedAt: now
    });
  }

  async updateMaterial(id: string, user: AuthenticatedUser, patch: ValidatedUpdateMaterialInput): Promise<StudyMaterialDto> {
    return this.store.updateMaterial(id, user.uid, patch);
  }

  async deleteMaterial(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deleteMaterial(id, user.uid);
  }

  async listDecks(user: AuthenticatedUser): Promise<StudyFlashcardDeckDto[]> {
    return this.store.listDecks(user.uid);
  }

  async saveDeck(input: ValidatedSaveFlashcardDeckInput, user: AuthenticatedUser): Promise<StudyFlashcardDeckDto> {
    const now = new Date().toISOString();
    const id = `deck_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveDeck({
      id,
      userId: user.uid,
      title: input.title,
      topic: input.topic,
      subject: input.subject,
      language: input.language,
      cards: input.cards,
      createdAt: now,
      updatedAt: now
    });
  }

  async updateDeck(id: string, user: AuthenticatedUser, patch: ValidatedUpdateFlashcardDeckInput): Promise<StudyFlashcardDeckDto> {
    return this.store.updateDeck(id, user.uid, patch);
  }

  async deleteDeck(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deleteDeck(id, user.uid);
  }

  async listQuizAttempts(user: AuthenticatedUser): Promise<StudyQuizAttemptDto[]> {
    return this.store.listQuizAttempts(user.uid);
  }

  async saveQuizAttempt(input: ValidatedSaveQuizAttemptInput, user: AuthenticatedUser): Promise<StudyQuizAttemptDto> {
    const id = `qatt_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.saveQuizAttempt({
      id,
      userId: user.uid,
      title: input.title,
      topic: input.topic,
      subject: input.subject,
      difficulty: input.difficulty,
      totalQuestions: input.totalQuestions,
      correctCount: input.correctCount,
      incorrectQuestions: input.incorrectQuestions,
      createdAt: new Date().toISOString()
    });
  }

  async deleteQuizAttempt(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deleteQuizAttempt(id, user.uid);
  }

  async listPlans(user: AuthenticatedUser): Promise<StudyPlanDto[]> {
    return this.store.listPlans(user.uid);
  }

  async savePlan(input: ValidatedSavePlanInput, user: AuthenticatedUser): Promise<StudyPlanDto> {
    const now = new Date().toISOString();
    const id = `plan_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    return this.store.savePlan({
      id,
      userId: user.uid,
      goalTitle: input.goalTitle,
      subject: input.subject,
      timeframe: input.timeframe,
      targetDate: input.targetDate,
      notes: input.notes,
      tasks: input.tasks,
      createdAt: now,
      updatedAt: now
    });
  }

  async updatePlan(id: string, user: AuthenticatedUser, patch: ValidatedUpdatePlanInput): Promise<StudyPlanDto> {
    return this.store.updatePlan(id, user.uid, patch);
  }

  async deletePlan(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deletePlan(id, user.uid);
  }

  private async persistMaterial(params: {
    userId: string;
    materialType: StudyMaterialType;
    subject: StudySubjectId;
    title: string;
    content: string;
    language: string;
    sourceFileName?: string;
    provider: ProviderId;
    model: string;
    now: string;
  }): Promise<string> {
    const id = `mat_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    await this.store.saveMaterial({
      id,
      userId: params.userId,
      materialType: params.materialType,
      subject: params.subject,
      title: params.title.slice(0, 180),
      content: params.content,
      language: params.language,
      isBookmarked: false,
      sourceFileName: params.sourceFileName,
      provider: params.provider,
      model: params.model,
      createdAt: params.now,
      updatedAt: params.now
    });
    return id;
  }

  private async invokeJsonPrompt(
    requestedProvider: RequestedProviderId,
    requestedModel: string,
    responseLanguage: string,
    user: AuthenticatedUser,
    systemPrompt: string,
    userPrompt: string,
    context: ChatContextMessage[] = []
  ): Promise<{ providerId: ProviderId; modelId: string; json: Record<string, unknown>; rawText: string }> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider,
      requestedModel,
      message: userPrompt,
      responseLanguage,
      userTier: user.tier,
      attachments: []
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'study'
    });

    const candidates = [{ provider: selection.provider, model: selection.model }, ...selection.fallbackCandidates];
    let lastError: unknown;
    for (const candidate of candidates) {
      try {
        const result = await candidate.provider.generateChatCompletion({
          modelId: candidate.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context,
          timeoutMs: Math.max(this.env.requestTimeoutMs, 60_000)
        });
        const json = this.extractJsonObject(result.text);
        return {
          providerId: result.providerId,
          modelId: result.modelId,
          json,
          rawText: result.text.trim()
        };
      } catch (err) {
        lastError = err;
      }
    }

    if (lastError instanceof AppHttpError) throw lastError;
    throw new AppHttpError(
      503,
      'PROVIDER_UNAVAILABLE',
      lastError instanceof Error ? lastError.message : 'All configured AI study providers failed.'
    );
  }

  private extractJsonObject(raw: string): Record<string, unknown> {
    const cleaned = raw
      .trim()
      .replace(/^```(?:json)?\s*/i, '')
      .replace(/```$/i, '')
      .trim();
    const start = cleaned.indexOf('{');
    const end = cleaned.lastIndexOf('}');
    if (start >= 0 && end > start) {
      try {
        const parsed = JSON.parse(cleaned.slice(start, end + 1)) as unknown;
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          return parsed as Record<string, unknown>;
        }
      } catch {
        // Fallback handled below
      }
    }
    return { content: cleaned };
  }

  private parseQuizQuestions(raw: unknown, requestedType: string): StudyQuizQuestionDto[] {
    if (!Array.isArray(raw)) return [];
    const results: StudyQuizQuestionDto[] = [];
    raw.forEach((entry, idx) => {
      if (!entry || typeof entry !== 'object' || Array.isArray(entry)) return;
      const rec = entry as Record<string, unknown>;
      const prompt = this.asString(rec.prompt);
      const correctAnswer = this.asString(rec.correctAnswer);
      if (!prompt || !correctAnswer) return;
      const rawType = this.asString(rec.type).toLowerCase();
      const qType: StudyQuizQuestionDto['type'] =
        rawType === 'true_false' || requestedType === 'true_false'
          ? 'true_false'
          : rawType === 'short_answer' || requestedType === 'short_answer'
            ? 'short_answer'
            : 'multiple_choice';
      let options = this.asStringArray(rec.options);
      if (qType === 'true_false' && options.length === 0) {
        options = ['True', 'False'];
      }
      const acceptable = this.asStringArray(rec.acceptableAnswers);
      results.push({
        id: this.asString(rec.id) || `q_${idx + 1}`,
        type: qType,
        prompt,
        options,
        correctAnswer,
        acceptableAnswers: acceptable.length > 0 ? acceptable : [correctAnswer],
        explanation: this.asString(rec.explanation)
      });
    });
    return results;
  }

  private parseFlashcards(raw: unknown): StudyFlashcardDto[] {
    if (!Array.isArray(raw)) return [];
    const cards: StudyFlashcardDto[] = [];
    raw.forEach((entry, idx) => {
      if (!entry || typeof entry !== 'object' || Array.isArray(entry)) return;
      const rec = entry as Record<string, unknown>;
      const front = this.asString(rec.front);
      const back = this.asString(rec.back);
      if (!front || !back) return;
      cards.push({
        id: this.asString(rec.id) || `card_${idx + 1}`,
        front,
        back,
        hint: this.asString(rec.hint),
        status: 'new'
      });
    });
    return cards;
  }

  private parsePracticeQuestions(raw: unknown): StudyPracticeQuestionDto[] {
    if (!Array.isArray(raw)) return [];
    const questions: StudyPracticeQuestionDto[] = [];
    raw.forEach((entry, idx) => {
      if (!entry || typeof entry !== 'object' || Array.isArray(entry)) return;
      const rec = entry as Record<string, unknown>;
      const prompt = this.asString(rec.prompt);
      if (!prompt) return;
      questions.push({
        id: this.asString(rec.id) || `pq_${idx + 1}`,
        prompt,
        hint: this.asString(rec.hint),
        steps: this.asStringArray(rec.steps),
        expectedAnswer: this.asString(rec.expectedAnswer),
        explanation: this.asString(rec.explanation)
      });
    });
    return questions;
  }

  private parseVocabularyItems(raw: unknown): LanguageVocabularyItemDto[] {
    if (!Array.isArray(raw)) return [];
    const items: LanguageVocabularyItemDto[] = [];
    for (const entry of raw) {
      if (!entry || typeof entry !== 'object' || Array.isArray(entry)) continue;
      const rec = entry as Record<string, unknown>;
      const term = this.asString(rec.term);
      if (!term) continue;
      items.push({
        term,
        pronunciation: this.asString(rec.pronunciation),
        meaning: this.asString(rec.meaning),
        exampleSentence: this.asString(rec.exampleSentence),
        translatedSentence: this.asString(rec.translatedSentence)
      });
    }
    return items;
  }

  private subjectLabel(id: StudySubjectId): string {
    return STUDY_SUBJECTS.find((s) => s.id === id)?.name ?? id;
  }

  private resolveMainText(candidate: unknown, rawText: string): string {
    const text = this.asString(candidate) || rawText.trim();
    if (!text) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned empty study output.');
    }
    return text;
  }

  private asString(val: unknown): string {
    return typeof val === 'string' ? val.trim() : '';
  }

  private asStringArray(val: unknown): string[] {
    if (!Array.isArray(val)) return [];
    return val
      .filter((x): x is string => typeof x === 'string')
      .map((x) => x.trim())
      .filter(Boolean);
  }
}
