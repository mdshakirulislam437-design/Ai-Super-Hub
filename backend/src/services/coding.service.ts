import { randomUUID } from 'node:crypto';
import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser, ProviderId, RequestedProviderId } from '../types/api.types.ts';
import type {
  CodingApiAssistantResponse,
  CodingCapabilitiesResponse,
  CodingConvertResponse,
  CodingDebugResponse,
  CodingExplainResponse,
  CodingGenerateResponse,
  CodingHistoryItemDto,
  CodingProjectPlanResponse,
  CodingRefactorResponse,
  CodingRegexResponse,
  CodingReviewFindingDto,
  CodingReviewResponse,
  CodingSqlResponse,
  CodingTaskMode
} from '../types/coding.types.ts';
import {
  detectDestructiveSqlKeywords,
  normalizeSeverity,
  sanitizeCredentialPlaceholders,
  SUPPORTED_CODING_LANGUAGES,
  type ValidatedCodingApiInput,
  type ValidatedCodingConvertInput,
  type ValidatedCodingDebugInput,
  type ValidatedCodingExplainInput,
  type ValidatedCodingGenerateInput,
  type ValidatedCodingProjectPlanInput,
  type ValidatedCodingRefactorInput,
  type ValidatedCodingRegexInput,
  type ValidatedCodingReviewInput,
  type ValidatedCodingSqlInput
} from '../utils/codingValidation.ts';
import { AppHttpError, buildMultilingualSystemInstruction } from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { CodingHistoryStore } from './codingHistory.store.ts';

const CODING_SAFETY_SYSTEM_RULES = [
  'CRITICAL CODING SAFETY & HONESTY RULES:',
  '1. Return ONLY valid JSON matching the exact schema requested. Do not wrap JSON in commentary outside the JSON object.',
  '2. NEVER claim you compiled, executed, or ran tests on code. You are a static AI assistant without an execution sandbox.',
  '3. NEVER output real API keys, tokens, or secrets; always use placeholders like <YOUR_API_KEY> or process.env.MY_API_KEY.',
  '4. Programming syntax in generated/refactored/converted code must remain valid regardless of explanation language.',
  '5. In code reviews, clearly indicate uncertain or speculative findings (isSpeculative: true) rather than asserting them as confirmed vulnerabilities.'
].join('\n');

export class CodingService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: CodingHistoryStore;
  private readonly router: AiRouterService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: CodingHistoryStore
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
  }

  getCapabilities(): CodingCapabilitiesResponse {
    const aiCodingAvailable = this.providers.some((p) => p.isConfigured());
    return {
      success: true,
      aiCodingAvailable,
      executionSandboxAvailable: false,
      executionSafetyNote:
        'Code execution is disabled: no isolated execution sandbox is active. Generated, reviewed, and suggested code is never executed automatically.',
      supportedLanguages: [...SUPPORTED_CODING_LANGUAGES],
      limitationsNote: aiCodingAvailable
        ? 'Live AI coding is connected. Framework support quality varies by chosen language and AI provider.'
        : 'No AI provider key is configured on the server. Live AI code generation, explanation, debugging, and review are unavailable.'
    };
  }

  async generateCode(
    input: ValidatedCodingGenerateInput,
    user: AuthenticatedUser
  ): Promise<CodingGenerateResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"title": string, "generatedCode": string, "explanation": string, "frameworkDisclaimer": string}.'
    ].join('\n\n');

    const userPrompt = [
      `Task: Generate clean, well-structured ${input.language} code.`,
      `Framework preference: ${input.framework}`,
      `Target platform: ${input.platform}`,
      `User specification: ${input.prompt}`,
      'Keep syntax valid for the chosen language; write explanation in the requested response language; use placeholders for any secrets.'
    ].join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const code = sanitizeCredentialPlaceholders(this.asString(ai.json.generatedCode));
    if (!code) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned empty generated code.');
    }

    const title = this.asString(ai.json.title) || `${input.language} Snippet`;
    const explanation = sanitizeCredentialPlaceholders(
      this.asString(ai.json.explanation) || `Generated ${input.language} implementation (static AI output, not compiled or executed).`
    );
    const frameworkDisclaimer =
      this.asString(ai.json.frameworkDisclaimer) ||
      `Generated targeting ${input.language} (${input.framework}). Verify dependencies and compile in your local toolchain.`;

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title,
      mode: 'generate',
      prompt: input.prompt,
      language: input.language,
      framework: input.framework,
      codeSnippet: code,
      explanation,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      title,
      language: input.language,
      framework: input.framework,
      platform: input.platform,
      generatedCode: code,
      explanation,
      frameworkDisclaimer,
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      isAiGenerated: true,
      createdAt: now
    };
  }

  async explainCode(
    input: ValidatedCodingExplainInput,
    user: AuthenticatedUser
  ): Promise<CodingExplainResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"summary": string, "explanation": string, "lineBreakdown": string[], "functionBreakdown": string[], "variableNotes": string[], "architectureNotes": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Language: ${input.language}`,
      `Explanation Style: ${input.explainStyle}`,
      `Response Language: ${input.responseLanguage}`,
      'Explain the following code accurately without altering or omitting the original behavior:',
      '```',
      input.code,
      '```'
    ].join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const now = new Date().toISOString();
    const summary = this.asString(ai.json.summary) || `${input.language} code explanation`;
    const explanation = this.asString(ai.json.explanation) || summary;

    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Explain: ${input.language}`,
      mode: 'explain',
      prompt: input.code.slice(0, 240),
      language: input.language,
      framework: input.explainStyle,
      codeSnippet: input.code,
      explanation,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      language: input.language,
      explainStyle: input.explainStyle,
      responseLanguage: input.responseLanguage,
      originalCode: input.code,
      summary,
      explanation,
      lineBreakdown: this.asStringArray(ai.json.lineBreakdown),
      functionBreakdown: this.asStringArray(ai.json.functionBreakdown),
      variableNotes: this.asStringArray(ai.json.variableNotes),
      architectureNotes: this.asStringArray(ai.json.architectureNotes),
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async debugCode(
    input: ValidatedCodingDebugInput,
    user: AuthenticatedUser
  ): Promise<CodingDebugResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"likelyCauses": string[], "problemExplanation": string, "correctedCode": string, "changeSummary": string[], "stillRequiresTesting": string[]}.',
      'Never state the bug is verified fixed; clearly list what the user still needs to compile and test.'
    ].join('\n\n');

    const userPrompt = [
      `Language: ${input.language}`,
      input.errorMessage ? `Error Message:\n${input.errorMessage}` : '',
      input.stackTrace ? `Stack Trace:\n${input.stackTrace}` : '',
      input.buildOutput ? `Build Output:\n${input.buildOutput}` : '',
      input.expectedBehavior ? `Expected Behavior: ${input.expectedBehavior}` : '',
      input.actualBehavior ? `Actual Behavior: ${input.actualBehavior}` : '',
      input.sourceCode ? `Source Code:\n\`\`\`\n${input.sourceCode}\n\`\`\`` : ''
    ]
      .filter(Boolean)
      .join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const correctedCode = sanitizeCredentialPlaceholders(
      this.asString(ai.json.correctedCode) || input.sourceCode
    );
    const problemExplanation =
      this.asString(ai.json.problemExplanation) || 'Static analysis complete; review likely causes below.';
    const stillRequiresTesting = this.asStringArray(ai.json.stillRequiresTesting);
    if (stillRequiresTesting.length === 0) {
      stillRequiresTesting.push(`Compile and run unit/integration tests for ${input.language} to verify the suggested fix.`);
    }

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Debug: ${input.language}`,
      mode: 'debug',
      prompt: input.errorMessage || input.sourceCode.slice(0, 240),
      language: input.language,
      framework: 'Debugging',
      codeSnippet: correctedCode,
      explanation: problemExplanation,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      language: input.language,
      originalCode: input.sourceCode,
      likelyCauses: this.asStringArray(ai.json.likelyCauses),
      problemExplanation,
      correctedCode,
      changeSummary: this.asStringArray(ai.json.changeSummary),
      stillRequiresTesting,
      fixedClaimDisclaimer:
        'Suggested fix has NOT been compiled or executed. Apply manually and verify with your compiler/tests.',
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async reviewCode(
    input: ValidatedCodingReviewInput,
    user: AuthenticatedUser
  ): Promise<CodingReviewResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"overallSummary": string, "findings": [{"severity": "Critical"|"High"|"Medium"|"Low"|"Suggestion", "category": string, "title": string, "explanation": string, "whyItMatters": string, "lineHint": string, "suggestedFix": string, "isSpeculative": boolean}]}.',
      'Review quality, readability, maintainability, bugs, error handling, performance, security, duplication, and naming. Mark runtime-dependent issues with isSpeculative: true.'
    ].join('\n\n');

    const userPrompt = [
      `Language: ${input.language}`,
      input.focusAreas.length > 0 ? `Focus areas: ${input.focusAreas.join(', ')}` : '',
      'Code to review:',
      '```',
      input.code,
      '```'
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const overallSummary = this.asString(ai.json.overallSummary) || 'Static AI code review completed.';
    const findings: CodingReviewFindingDto[] = Array.isArray(ai.json.findings)
      ? ai.json.findings
          .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
          .slice(0, 25)
          .map((item) => ({
            severity: normalizeSeverity(item.severity),
            category: this.asString(item.category) || 'Quality',
            title: this.asString(item.title) || 'Code observation',
            explanation: this.asString(item.explanation) || '',
            whyItMatters: this.asString(item.whyItMatters) || 'Improves correctness and maintainability.',
            lineHint: this.asString(item.lineHint) || undefined,
            suggestedFix: sanitizeCredentialPlaceholders(this.asString(item.suggestedFix)) || undefined,
            isSpeculative: typeof item.isSpeculative === 'boolean' ? item.isSpeculative : true
          }))
      : [];

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Review: ${input.language} (${findings.length} finding${findings.length === 1 ? '' : 's'})`,
      mode: 'review',
      prompt: input.code.slice(0, 240),
      language: input.language,
      framework: 'Code Review',
      codeSnippet: input.code,
      explanation: overallSummary,
      reviewSummary: overallSummary,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      language: input.language,
      originalCode: input.code,
      overallSummary,
      findings,
      speculativeNote:
        'Findings are static AI predictions and may include speculative concerns requiring manual runtime verification.',
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async refactorCode(
    input: ValidatedCodingRefactorInput,
    user: AuthenticatedUser
  ): Promise<CodingRefactorResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"refactoredCode": string, "changeSummary": string[], "potentialBehaviorChanges": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Language: ${input.language}`,
      `Refactoring goals: ${input.goals.length > 0 ? input.goals.join(', ') : 'structure, readability, naming, reduce duplication'}`,
      'Original code (preserve separately, return clean refactored code):',
      '```',
      input.code,
      '```'
    ].join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const refactoredCode = sanitizeCredentialPlaceholders(this.asString(ai.json.refactoredCode) || input.code);
    const changeSummary = this.asStringArray(ai.json.changeSummary);
    const potentialBehaviorChanges = this.asStringArray(ai.json.potentialBehaviorChanges);

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Refactor: ${input.language}`,
      mode: 'refactor',
      prompt: input.goals.join(', ') || 'Code refactoring',
      language: input.language,
      framework: 'Refactor',
      codeSnippet: refactoredCode,
      explanation: changeSummary.join('\n') || 'Code refactored for readability and maintainability.',
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      language: input.language,
      originalCode: input.code,
      refactoredCode,
      changeSummary,
      potentialBehaviorChanges,
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async convertCode(
    input: ValidatedCodingConvertInput,
    user: AuthenticatedUser
  ): Promise<CodingConvertResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"convertedCode": string, "incompatibleFeatures": string[], "manualChangesRequired": string[], "conversionDisclaimer": string}.'
    ].join('\n\n');

    const userPrompt = [
      `Convert from ${input.sourceLanguage} (${input.sourceFramework}) to ${input.targetLanguage} (${input.targetFramework}).`,
      'List incompatible language/framework APIs and required manual adjustments honestly.',
      '```',
      input.code,
      '```'
    ].join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const convertedCode = sanitizeCredentialPlaceholders(this.asString(ai.json.convertedCode));
    if (!convertedCode) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned empty converted code.');
    }

    const disclaimer =
      this.asString(ai.json.conversionDisclaimer) ||
      `Automated AI translation from ${input.sourceLanguage} to ${input.targetLanguage}. Manual review and compilation are required; perfect equivalence is not guaranteed.`;

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Convert: ${input.sourceLanguage} -> ${input.targetLanguage}`,
      mode: 'convert',
      prompt: `${input.sourceLanguage} (${input.sourceFramework}) -> ${input.targetLanguage} (${input.targetFramework})`,
      language: input.targetLanguage,
      framework: input.targetFramework,
      codeSnippet: convertedCode,
      explanation: disclaimer,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      sourceLanguage: input.sourceLanguage,
      targetLanguage: input.targetLanguage,
      sourceFramework: input.sourceFramework,
      targetFramework: input.targetFramework,
      originalCode: input.code,
      convertedCode,
      incompatibleFeatures: this.asStringArray(ai.json.incompatibleFeatures),
      manualChangesRequired: this.asStringArray(ai.json.manualChangesRequired),
      conversionDisclaimer: disclaimer,
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async sqlAssistant(
    input: ValidatedCodingSqlInput,
    user: AuthenticatedUser
  ): Promise<CodingSqlResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"sqlOutput": string, "explanation": string, "indexSuggestions": string[], "safetyWarnings": string[]}.',
      'Generate parameterized queries where appropriate and warn before destructive SQL operations.'
    ].join('\n\n');

    const userPrompt = [
      `SQL Dialect: ${input.dialect}`,
      `SQL Task: ${input.taskKind}`,
      `Request: ${input.prompt}`,
      input.schemaOrQuery ? `Existing Schema/Query/Error:\n${input.schemaOrQuery}` : ''
    ]
      .filter(Boolean)
      .join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const sqlOutput = sanitizeCredentialPlaceholders(this.asString(ai.json.sqlOutput));
    const destructiveWarnings = detectDestructiveSqlKeywords(`${sqlOutput}\n${input.schemaOrQuery}`);
    const safetyWarnings = [...new Set([...this.asStringArray(ai.json.safetyWarnings), ...destructiveWarnings])];

    const now = new Date().toISOString();
    const explanation = this.asString(ai.json.explanation) || `SQL ${input.taskKind} (${input.dialect})`;
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `SQL (${input.dialect}): ${input.prompt.slice(0, 48)}`,
      mode: 'sql',
      prompt: input.prompt,
      language: 'SQL',
      framework: input.dialect,
      codeSnippet: sqlOutput,
      explanation,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      dialect: input.dialect,
      taskKind: input.taskKind,
      sqlOutput,
      explanation,
      indexSuggestions: this.asStringArray(ai.json.indexSuggestions),
      safetyWarnings,
      destructiveExecutionBlocked: true,
      executionStatus: 'not_executed',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async regexAssistant(
    input: ValidatedCodingRegexInput,
    user: AuthenticatedUser
  ): Promise<CodingRegexResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"pattern": string, "flags": string, "explanation": string, "testExamples": [{"sample": string, "shouldMatch": boolean, "note": string}], "edgeCases": string[]}.'
    ].join('\n\n');

    const userPrompt = [
      `Regex Flavor: ${input.flavor}`,
      `Description: ${input.prompt}`,
      input.pattern ? `Provided Pattern: ${input.pattern}` : '',
      input.sampleInputs.length > 0 ? `User Test Samples: ${JSON.stringify(input.sampleInputs)}` : ''
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const pattern = this.asString(ai.json.pattern) || input.pattern;
    const explanation = this.asString(ai.json.explanation) || 'Regex breakdown';
    const testExamples = Array.isArray(ai.json.testExamples)
      ? ai.json.testExamples
          .filter((x): x is Record<string, unknown> => Boolean(x && typeof x === 'object'))
          .slice(0, 12)
          .map((x) => ({
            sample: this.asString(x.sample),
            shouldMatch: Boolean(x.shouldMatch),
            note: this.asString(x.note)
          }))
      : [];

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Regex: ${pattern.slice(0, 48)}`,
      mode: 'regex',
      prompt: input.prompt,
      language: 'Regex',
      framework: input.flavor,
      codeSnippet: pattern,
      explanation,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      flavor: input.flavor,
      pattern,
      flags: this.asString(ai.json.flags),
      explanation,
      testExamples,
      edgeCases: this.asStringArray(ai.json.edgeCases),
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async apiAssistant(
    input: ValidatedCodingApiInput,
    user: AuthenticatedUser
  ): Promise<CodingApiAssistantResponse> {
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"endpointSummary": string, "codeOrSpec": string, "requestExample": string, "responseExample": string, "authNotes": string}.',
      'NEVER output real API keys or tokens; use <YOUR_API_KEY> or <YOUR_BEARER_TOKEN>.'
    ].join('\n\n');

    const userPrompt = [
      `API Task: ${input.taskKind}`,
      `Client/Server Language: ${input.language}`,
      `Auth Pattern: ${input.authPattern}`,
      `Description: ${input.prompt}`,
      input.endpointOrError ? `Endpoint / Error Context:\n${input.endpointOrError}` : ''
    ]
      .filter(Boolean)
      .join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const codeOrSpec = sanitizeCredentialPlaceholders(this.asString(ai.json.codeOrSpec));
    const requestExample = sanitizeCredentialPlaceholders(this.asString(ai.json.requestExample));
    const responseExample = sanitizeCredentialPlaceholders(this.asString(ai.json.responseExample));
    const endpointSummary = this.asString(ai.json.endpointSummary) || `API ${input.taskKind}`;

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `API: ${input.prompt.slice(0, 48)}`,
      mode: 'api',
      prompt: input.prompt,
      language: input.language,
      framework: input.authPattern,
      codeSnippet: codeOrSpec,
      explanation: endpointSummary,
      projectReference: input.projectReference || undefined,
      now
    });

    return {
      success: true,
      historyId,
      taskKind: input.taskKind,
      language: input.language,
      endpointSummary,
      codeOrSpec,
      requestExample,
      responseExample,
      authNotes: sanitizeCredentialPlaceholders(this.asString(ai.json.authNotes)),
      secretPlaceholderNotice: 'All credential examples use safe placeholders. Keep API secrets in backend environment variables.',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async projectPlan(
    input: ValidatedCodingProjectPlanInput,
    user: AuthenticatedUser
  ): Promise<CodingProjectPlanResponse> {
    const inspectedCount = input.suppliedFiles.filter((f) => Boolean(f.content && f.content.trim().length > 0)).length;
    const systemPrompt = [
      CODING_SAFETY_SYSTEM_RULES,
      buildMultilingualSystemInstruction(input.responseLanguage).systemInstruction,
      'Respond with JSON: {"projectTitle": string, "architectureSummary": string, "fileTree": string[], "modulesPlan": string[], "generatedFilePath": string, "generatedFileContent": string, "dependencyNotes": string[], "setupInstructions": string[], "implementationChecklist": string[]}.',
      'Inspect ONLY the suppliedFiles explicitly provided below. Never claim to have read unprovided repository files or edited files on disk.'
    ].join('\n\n');

    const suppliedBlock =
      input.suppliedFiles.length === 0
        ? 'No project files were supplied by the user.'
        : input.suppliedFiles
            .map((f) =>
              f.content
                ? `FILE: ${f.path}\n\`\`\`\n${f.content.slice(0, 3500)}\n\`\`\``
                : `FILE PATH (content not provided): ${f.path}`
            )
            .join('\n\n');

    const userPrompt = [
      `Target Stack: ${input.targetStack}`,
      `Project Description: ${input.projectDescription}`,
      input.requestedFilePath ? `Requested Individual File to Generate: ${input.requestedFilePath}` : '',
      suppliedBlock
    ]
      .filter(Boolean)
      .join('\n\n');

    const ai = await this.invokeJsonPrompt(input.provider, input.model, input.responseLanguage, user, systemPrompt, userPrompt);
    const projectTitle = this.asString(ai.json.projectTitle) || 'Software Project Plan';
    const architectureSummary = this.asString(ai.json.architectureSummary) || 'Modular project architecture';
    const generatedFileContent = sanitizeCredentialPlaceholders(this.asString(ai.json.generatedFileContent));

    const now = new Date().toISOString();
    const historyId = await this.saveHistoryRecord({
      userId: user.uid,
      title: `Project: ${projectTitle}`,
      mode: 'project_plan',
      prompt: input.projectDescription,
      language: input.targetStack,
      framework: input.targetStack,
      codeSnippet: generatedFileContent || this.asStringArray(ai.json.fileTree).join('\n'),
      explanation: architectureSummary,
      projectReference: input.projectReference || projectTitle,
      now
    });

    return {
      success: true,
      historyId,
      projectTitle,
      architectureSummary,
      fileTree: this.asStringArray(ai.json.fileTree),
      modulesPlan: this.asStringArray(ai.json.modulesPlan),
      generatedFilePath: this.asString(ai.json.generatedFilePath) || input.requestedFilePath || undefined,
      generatedFileContent: generatedFileContent || undefined,
      dependencyNotes: this.asStringArray(ai.json.dependencyNotes),
      setupInstructions: this.asStringArray(ai.json.setupInstructions),
      implementationChecklist: this.asStringArray(ai.json.implementationChecklist),
      inspectedFilesCount: inspectedCount,
      inspectionScopeNote:
        inspectedCount > 0
          ? `Analyzed ${inspectedCount} user-supplied file(s). No unprovided files or local repositories were accessed or modified.`
          : 'Plan generated solely from your text description. No external files or repositories were inspected or modified.',
      provider: ai.providerId,
      model: ai.modelId,
      createdAt: now
    };
  }

  async listHistory(user: AuthenticatedUser, limit = 50): Promise<CodingHistoryItemDto[]> {
    return this.store.listItems(user.uid, limit);
  }

  async updateHistory(
    id: string,
    user: AuthenticatedUser,
    patch: { title?: string; isFavorite?: boolean }
  ): Promise<CodingHistoryItemDto> {
    return this.store.updateItem(id, user.uid, patch);
  }

  async deleteHistory(id: string, user: AuthenticatedUser): Promise<boolean> {
    return this.store.deleteItem(id, user.uid);
  }

  private async saveHistoryRecord(params: {
    userId: string;
    title: string;
    mode: CodingTaskMode;
    prompt: string;
    language: string;
    framework: string;
    codeSnippet: string;
    explanation: string;
    reviewSummary?: string;
    projectReference?: string;
    now: string;
  }): Promise<string> {
    const id = `code_${randomUUID().replace(/-/g, '').slice(0, 12)}`;
    await this.store.saveItem({
      id,
      userId: params.userId,
      title: params.title.slice(0, 120),
      mode: params.mode,
      prompt: params.prompt.slice(0, 2000),
      language: params.language,
      framework: params.framework,
      codeSnippet: params.codeSnippet,
      explanation: params.explanation,
      reviewSummary: params.reviewSummary,
      projectReference: params.projectReference,
      isFavorite: false,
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
    userPrompt: string
  ): Promise<{ providerId: ProviderId; modelId: string; json: Record<string, unknown> }> {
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
      taskType: 'coding'
    });

    const candidates = [{ provider: selection.provider, model: selection.model }, ...selection.fallbackCandidates];
    let lastError: unknown;
    for (const candidate of candidates) {
      try {
        const result = await candidate.provider.generateChatCompletion({
          modelId: candidate.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context: [],
          timeoutMs: Math.max(this.env.requestTimeoutMs, 60_000)
        });
        const parsed = this.extractJsonObject(result.text);
        return {
          providerId: result.providerId,
          modelId: result.modelId,
          json: parsed
        };
      } catch (err) {
        lastError = err;
      }
    }
    throw lastError instanceof Error
      ? lastError
      : new AppHttpError(503, 'PROVIDER_UNAVAILABLE', 'All configured AI coding providers failed.');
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
        // Fallback below
      }
    }
    return {
      generatedCode: cleaned,
      explanation: cleaned,
      overallSummary: cleaned,
      problemExplanation: cleaned,
      architectureSummary: cleaned
    };
  }

  private asString(val: unknown): string {
    return typeof val === 'string' ? val.trim() : '';
  }

  private asStringArray(val: unknown): string[] {
    if (!Array.isArray(val)) return [];
    return val
      .filter((x): x is string => typeof x === 'string')
      .map((x) => x.trim())
      .filter((x) => x.length > 0);
  }
}
