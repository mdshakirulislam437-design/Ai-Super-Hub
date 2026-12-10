import type { BackendEnvironment } from '../config/environment.ts';
import type { UsageLimitTracker } from '../middleware/rateLimit.middleware.ts';
import type { AIProvider } from '../providers/AIProvider.interface.ts';
import type { AuthenticatedUser, ProviderId, RequestedProviderId } from '../types/api.types.ts';
import type {
  AnalyzeFileResponse,
  AnalyzeImageFileResponse,
  CompareFilesResponse,
  FileAnalysisCapabilitiesResponse,
  FileAnalysisHistoryItemDto,
  FileAnalysisTask,
  FileChatResponse,
  StoredUploadedFileDto
} from '../types/fileAnalysis.types.ts';
import {
  FILE_ANALYSIS_RETENTION_DAYS,
  FILE_ANALYSIS_STORAGE_QUOTA_BYTES,
  MAX_FILE_ANALYSIS_EXTRACTED_CHARS,
  MAX_FILE_ANALYSIS_UPLOAD_BYTES,
  type ValidatedAnalyzeFileInput,
  type ValidatedAnalyzeImageFileInput,
  type ValidatedCompareFilesInput,
  type ValidatedFileChatInput,
  type ValidatedRegisterFileInput
} from '../utils/fileAnalysisValidation.ts';
import { AppHttpError } from '../utils/validation.ts';
import { AiRouterService } from './aiRouter.service.ts';
import type { FileAnalysisStore } from './fileAnalysis.store.ts';
import type { NotificationService } from './notification.service.ts';

export class FileAnalysisService {
  private readonly providers: AIProvider[];
  private readonly env: BackendEnvironment;
  private readonly usageLimiter: UsageLimitTracker;
  private readonly store: FileAnalysisStore;
  private readonly router: AiRouterService;
  private readonly notificationService?: NotificationService;

  constructor(
    providers: AIProvider[],
    env: BackendEnvironment,
    usageLimiter: UsageLimitTracker,
    store: FileAnalysisStore,
    notificationService?: NotificationService
  ) {
    this.providers = providers;
    this.env = env;
    this.usageLimiter = usageLimiter;
    this.store = store;
    this.router = new AiRouterService(providers);
    this.notificationService = notificationService;
  }

  getCapabilities(): FileAnalysisCapabilitiesResponse {
    const aiAnalysisAvailable = this.providers.some((p) => p.isConfigured());
    const visionOcrAvailable = this.providers.some(
      (p) => p.isConfigured() && p.getImageCapabilities().supportsAnalysis
    );

    const notes: string[] = [];
    if (!aiAnalysisAvailable) {
      notes.push('No backend AI provider key is configured for AI summaries, Q&A, or cross-file comparison.');
    }
    if (!visionOcrAvailable) {
      notes.push('No vision-capable AI/OCR provider key is configured for image text OCR, diagram reading, or scanned PDF OCR.');
    }

    return {
      success: true,
      aiAnalysisAvailable,
      visionOcrAvailable,
      supportedFormats: {
        documents: ['pdf', 'docx', 'txt', 'md'],
        spreadsheets: ['xlsx', 'csv'],
        presentations: ['pptx'],
        images: ['jpg', 'jpeg', 'png', 'webp']
      },
      maxFileSizeBytes: MAX_FILE_ANALYSIS_UPLOAD_BYTES,
      maxImageUploadBytes: this.env.maxImageUploadBytes,
      maxExtractedChars: MAX_FILE_ANALYSIS_EXTRACTED_CHARS,
      storageQuotaBytes: FILE_ANALYSIS_STORAGE_QUOTA_BYTES,
      retentionDays: FILE_ANALYSIS_RETENTION_DAYS,
      limitationsNote:
        notes.length === 0
          ? 'Document parsers, spreadsheet analytics, presentation extraction, AI grounding, and vision/OCR providers are ready.'
          : notes.join(' ')
    };
  }

  async registerFile(
    input: ValidatedRegisterFileInput,
    user: AuthenticatedUser
  ): Promise<StoredUploadedFileDto> {
    return this.store.saveFile({
      userId: user.uid,
      fileName: input.fileName,
      serverFileName: input.serverFileName,
      displayLabel: input.displayLabel,
      extension: input.extension,
      category: input.category,
      mimeType: input.mimeType,
      sizeBytes: input.sizeBytes,
      extractedText: input.extractedText,
      extractionStatus: input.extractionStatus,
      extractionNote: input.extractionNote,
      pageCount: input.pageCount,
      slideCount: input.slideCount,
      sheetNames: input.sheetNames,
      rowCount: input.rowCount,
      columnCount: input.columnCount
    });
  }

  async getFileForDownload(userId: string, fileId: string): Promise<StoredUploadedFileDto> {
    return this.store.getFile(userId, fileId);
  }

  async listFiles(userId: string) {
    const [files, storage] = await Promise.all([
      this.store.listFiles(userId),
      this.store.getStorageUsage(userId)
    ]);
    return { files, storage };
  }

  async renameFile(userId: string, fileId: string, displayLabel: string): Promise<StoredUploadedFileDto> {
    return this.store.renameFile(userId, fileId, displayLabel);
  }

  async deleteFile(userId: string, fileId: string): Promise<void> {
    return this.store.deleteFile(userId, fileId);
  }

  async listHistory(userId: string): Promise<FileAnalysisHistoryItemDto[]> {
    return this.store.listHistory(userId);
  }

  async toggleSavedHistory(userId: string, historyId: string): Promise<FileAnalysisHistoryItemDto> {
    return this.store.toggleSavedHistory(userId, historyId);
  }

  async deleteHistory(userId: string, historyId: string): Promise<void> {
    return this.store.deleteHistory(userId, historyId);
  }

  async analyzeFile(
    input: ValidatedAnalyzeFileInput,
    user: AuthenticatedUser
  ): Promise<AnalyzeFileResponse> {
    if (input.fileId) {
      await this.store.getFile(user.uid, input.fileId);
    }

    const systemPrompt = [
      'You are an exact, evidence-grounded AI File Analysis assistant.',
      'Return ONLY valid JSON matching: {"answerPresentInSource": boolean, "resultText": string, "references": string[]}.',
      'STRICT GROUNDING RULES:',
      '1. Use ONLY information explicitly present in the provided extracted file content.',
      '2. NEVER invent page numbers, slide numbers, sheet names, row indices, dates, names, or figures.',
      '3. Cite markers such as [Page 2], [Slide 3], [Sheet: Name], or section headings ONLY when those markers literally appear in the extracted text.',
      '4. If the requested answer or detail is not present in the extracted content, set answerPresentInSource=false and state clearly that the file does not contain that information.',
      `Write resultText cleanly in language code "${input.responseLanguage}" when natural, preserving exact quoted terms/numbers.`
    ].join('\n');

    const userPrompt = [
      `File Name: ${input.fileName}`,
      `Category: ${input.category}`,
      input.extractionNote ? `Extraction Note: ${input.extractionNote}` : '',
      `Task: ${this.describeTask(input.task)}`,
      input.question ? `User Question / Focus: ${input.question}` : '',
      'Extracted File Content:',
      '<<<FILE_CONTENT>>>',
      input.extractedText,
      '<<<END_FILE_CONTENT>>>'
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.responseLanguage,
      user,
      systemPrompt,
      userPrompt
    );

    const resultText = this.asString(ai.json.resultText) || this.asString(ai.rawText);
    if (!resultText) {
      throw new AppHttpError(502, 'EMPTY_ANALYSIS', 'AI provider returned an empty file analysis response.');
    }
    const answerPresentInSource = ai.json.answerPresentInSource !== false;
    const references = this.asStringArray(ai.json.references).slice(0, 20);

    const historyItem = await this.store.saveHistory({
      userId: user.uid,
      fileIds: input.fileId ? [input.fileId] : [],
      fileNames: [input.fileName],
      task: input.task,
      title: `${input.fileName} — ${this.taskLabel(input.task)}`,
      resultText,
      references,
      isSaved: false,
      provider: ai.provider,
      model: ai.model
    });

    if (this.notificationService) {
      await this.notificationService.dispatchToUser({
        uid: user.uid,
        eventKey: `ai_file_done:${historyItem.id}`,
        category: 'ai_studio',
        severity: 'success',
        localizedKey: 'ai.file_analysis.completed',
        localizedParams: { summary: input.fileName.slice(0, 60) },
        actionRoute: 'files',
        resourceId: historyItem.id
      });
    }

    return {
      success: true,
      historyItem,
      answerPresentInSource,
      references,
      resultText,
      provider: ai.provider,
      model: ai.model
    };
  }

  async chatWithFiles(
    input: ValidatedFileChatInput,
    user: AuthenticatedUser
  ): Promise<FileChatResponse> {
    for (const file of input.files) {
      if (file.fileId) {
        await this.store.getFile(user.uid, file.fileId);
      }
    }

    const systemPrompt = [
      'You are an evidence-grounded multi-file Q&A assistant.',
      'Return ONLY valid JSON: {"answerFoundInFiles": boolean, "answer": string, "references": string[]}.',
      'CRITICAL GROUNDING RULES:',
      '- Answer ONLY from the provided file excerpts.',
      '- Cite file name plus [Page N], [Slide N], [Sheet: X], or section titles ONLY when those exact markers appear in the context.',
      '- Never fabricate references, page numbers, or numbers.',
      '- If the answer is not in the uploaded files, set answerFoundInFiles=false and explain honestly what is missing.',
      `Respond in language "${input.responseLanguage}".`
    ].join('\n');

    const contextBlocks = input.files
      .map(
        (f, idx) =>
          `--- FILE ${idx + 1}: ${f.fileName} (${f.category}) ---\n${f.extractedText}`
      )
      .join('\n\n');

    const priorTurns = input.history
      .map((t) => `${t.role === 'user' ? 'User' : 'Assistant'}: ${t.content}`)
      .join('\n');

    const userPrompt = [
      contextBlocks,
      priorTurns ? `\nPrevious conversation:\n${priorTurns}` : '',
      `\nCurrent Question: ${input.question}`
    ]
      .filter(Boolean)
      .join('\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.responseLanguage,
      user,
      systemPrompt,
      userPrompt
    );

    const answer = this.asString(ai.json.answer) || this.asString(ai.json.resultText) || this.asString(ai.rawText);
    if (!answer) {
      throw new AppHttpError(502, 'EMPTY_RESPONSE', 'AI provider returned an empty chat answer.');
    }
    const answerFoundInFiles = ai.json.answerFoundInFiles !== false;
    const references = this.asStringArray(ai.json.references).slice(0, 20);

    const saved = await this.store.saveHistory({
      userId: user.uid,
      fileIds: input.fileIds,
      fileNames: input.files.map((f) => f.fileName),
      task: 'chat',
      title: `Q&A: ${input.question.slice(0, 64)}`,
      resultText: answer,
      references,
      isSaved: false,
      provider: ai.provider,
      model: ai.model
    });

    return {
      success: true,
      answer,
      answerFoundInFiles,
      references,
      provider: ai.provider,
      model: ai.model,
      historyItemId: saved.id
    };
  }

  async compareFiles(
    input: ValidatedCompareFilesInput,
    user: AuthenticatedUser
  ): Promise<CompareFilesResponse> {
    for (const file of input.files) {
      if (file.fileId) {
        await this.store.getFile(user.uid, file.fileId);
      }
    }

    const unreadableFiles = input.files
      .filter((f) => !f.extractedText || f.extractedText.trim().length === 0)
      .map((f) => f.fileName);

    if (unreadableFiles.length > 0) {
      return {
        success: true,
        comparable: false,
        unreadableFiles,
        comparisonSummary:
          `Cannot compare all selected files because readable text/data could not be extracted from: ${unreadableFiles.join(', ')}.`,
        commonPoints: [],
        differences: [],
        references: []
      };
    }

    const systemPrompt = [
      'You compare uploaded files accurately and objectively.',
      'Return ONLY valid JSON: {"comparisonSummary": string, "commonPoints": string[], "differences": string[], "references": string[]}.',
      'State ONLY verified similarities and differences grounded in the file contents provided. Cite page/slide/sheet markers ONLY if present in the input.',
      `Respond in language "${input.responseLanguage}".`
    ].join('\n');

    const body = input.files
      .map((f, i) => `=== FILE ${i + 1}: ${f.fileName} (${f.category}) ===\n${f.extractedText}`)
      .join('\n\n');

    const userPrompt = [
      input.focus ? `Comparison Focus: ${input.focus}` : 'Compare structure, facts, figures, key topics, and version differences.',
      body
    ].join('\n\n');

    const ai = await this.invokeJsonPrompt(
      input.provider,
      input.model,
      input.responseLanguage,
      user,
      systemPrompt,
      userPrompt
    );

    const comparisonSummary = this.asString(ai.json.comparisonSummary) || this.asString(ai.rawText);
    const commonPoints = this.asStringArray(ai.json.commonPoints).slice(0, 12);
    const differences = this.asStringArray(ai.json.differences).slice(0, 12);
    const references = this.asStringArray(ai.json.references).slice(0, 20);

    const historyItem = await this.store.saveHistory({
      userId: user.uid,
      fileIds: input.files.map((f) => f.fileId).filter((id): id is string => Boolean(id)),
      fileNames: input.files.map((f) => f.fileName),
      task: 'compare_files',
      title: `Compare: ${input.files.map((f) => f.fileName).join(' vs ').slice(0, 72)}`,
      resultText: comparisonSummary,
      references,
      isSaved: false,
      provider: ai.provider,
      model: ai.model
    });

    return {
      success: true,
      comparable: true,
      unreadableFiles: [],
      comparisonSummary,
      commonPoints,
      differences,
      references,
      provider: ai.provider,
      model: ai.model,
      historyItem
    };
  }

  async analyzeImageFile(
    input: ValidatedAnalyzeImageFileInput,
    user: AuthenticatedUser
  ): Promise<AnalyzeImageFileResponse> {
    const visionProvider = this.selectVisionProvider(input.provider);
    const caps = visionProvider.getImageCapabilities();
    const modelId =
      input.model && caps.analysisModels.includes(input.model)
        ? input.model
        : caps.analysisModels[0] ?? visionProvider.getSupportedModels()[0]?.id ?? 'general';

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: 'general',
      taskType: 'image_input'
    });

    const systemPrompt = [
      'You are an honest visual inspection and OCR analyzer.',
      'Return ONLY valid JSON: {"extractedText": string, "observations": string, "uncertainInterpretations": string, "answer": string}.',
      'RULES:',
      '- "extractedText": copy only clearly legible visible text/labels/numbers verbatim (empty string if none).',
      '- "observations": describe strictly what is directly visible in the image (shapes, layout, chart axes, colors, objects).',
      '- "uncertainInterpretations": list anything partially obscured, blurry, low-resolution, or inferred beyond literal pixels.',
      '- "answer": directly answer the user request cleanly while distinguishing visual facts from guesses.'
    ].join('\n');

    const taskPrompt =
      input.task === 'image_ocr'
        ? 'Extract all visible printed or handwritten text accurately (OCR) and summarize what labels appear.'
        : input.task === 'image_diagram'
          ? 'Analyze any diagram, chart, axes, data series, or workflow shown in this image.'
          : input.question || 'Inspect this image, extract visible text if present, and summarize what is shown.';

    const raw = await visionProvider.analyzeImage({
      modelId,
      prompt: `${taskPrompt}\nRespond in language "${input.responseLanguage}".`,
      imageBase64: input.imageBase64,
      mimeType: input.mimeType,
      systemPrompt,
      followUpContext: [],
      timeoutMs: this.env.imageRequestTimeoutMs
    });

    const parsed = this.extractJsonObject(raw.analysis) ?? {};
    const extractedText = this.asString(parsed.extractedText);
    const observations = this.asString(parsed.observations) || raw.analysis.trim();
    const uncertainInterpretations = this.asString(parsed.uncertainInterpretations);
    const answer = this.asString(parsed.answer) || observations;

    const historyItem = await this.store.saveHistory({
      userId: user.uid,
      fileIds: [],
      fileNames: [input.fileName],
      task: input.task,
      title: `${input.fileName} — Image Inspection`,
      resultText: answer,
      references: [input.fileName],
      isSaved: false,
      provider: raw.providerId,
      model: raw.modelId
    });

    return {
      success: true,
      fileName: input.fileName,
      observations,
      extractedText,
      uncertainInterpretations,
      answer,
      provider: raw.providerId,
      model: raw.modelId,
      historyItem
    };
  }

  private selectVisionProvider(requestedProvider: RequestedProviderId): AIProvider {
    if (requestedProvider !== 'auto') {
      const explicit = this.providers.find((p) => p.providerId === requestedProvider);
      if (!explicit || !explicit.isConfigured()) {
        throw new AppHttpError(
          503,
          'VISION_OCR_UNAVAILABLE',
          `Selected vision/OCR provider (${requestedProvider}) is not configured on the backend.`
        );
      }
      if (!explicit.getImageCapabilities().supportsAnalysis) {
        throw new AppHttpError(
          400,
          'VISION_NOT_SUPPORTED',
          `${explicit.displayName} does not support vision or OCR analysis.`
        );
      }
      return explicit;
    }

    const capable = this.providers.find(
      (p) => p.isConfigured() && p.getImageCapabilities().supportsAnalysis
    );
    if (!capable) {
      throw new AppHttpError(
        503,
        'VISION_OCR_UNAVAILABLE',
        'No vision-capable OCR provider is configured on the backend. Configure Gemini, OpenAI, or Claude API keys for image OCR and diagram inspection.'
      );
    }
    return capable;
  }

  private async invokeJsonPrompt(
    requestedProvider: RequestedProviderId,
    requestedModel: string,
    responseLanguage: string,
    user: AuthenticatedUser,
    systemPrompt: string,
    userPrompt: string
  ): Promise<{ provider: ProviderId; model: string; json: Record<string, unknown>; rawText: string }> {
    const selection = this.router.selectProviderAndModel({
      requestedProvider,
      requestedModel: requestedModel || 'general',
      message: `analyze file ${userPrompt.slice(0, 120)}`,
      responseLanguage,
      userTier: user.tier
    });

    this.usageLimiter.checkAndConsume({
      uid: user.uid,
      tier: user.tier,
      modelCategory: selection.modelCategory,
      taskType: 'general'
    });

    const attempts = [
      { provider: selection.provider, model: selection.model },
      ...selection.fallbackCandidates
    ];

    let lastErr: unknown;
    for (const attempt of attempts) {
      try {
        const res = await attempt.provider.generateChatCompletion({
          modelId: attempt.model.id,
          systemPrompt,
          userMessage: userPrompt,
          context: [],
          timeoutMs: this.env.requestTimeoutMs,
          temperature: 0.2
        });
        const parsed = this.extractJsonObject(res.text) ?? {};
        return {
          provider: res.providerId,
          model: res.modelId,
          json: parsed,
          rawText: res.text.trim()
        };
      } catch (err) {
        lastErr = err;
      }
    }

    if (lastErr instanceof AppHttpError) throw lastErr;
    throw new AppHttpError(
      502,
      'FILE_ANALYSIS_PROVIDER_ERROR',
      lastErr instanceof Error ? lastErr.message : 'AI provider failed or timed out during file analysis.'
    );
  }

  private describeTask(task: FileAnalysisTask): string {
    switch (task) {
      case 'summary':
        return 'Provide a clear, comprehensive summary grounded strictly in the extracted content.';
      case 'explain':
        return 'Explain the complex or technical sections in clear, accessible language.';
      case 'important_info':
        return 'Extract the most critical obligations, decisions, metrics, and takeaways.';
      case 'key_topics':
        return 'Identify and organize the main topics and themes covered.';
      case 'bullets':
        return 'Produce a concise structured bullet-point summary.';
      case 'qa_set':
        return 'Generate grounded question-and-answer pairs verified directly against the file.';
      case 'entities':
        return 'Extract explicitly mentioned dates, deadlines, people/organization names, and numeric figures.';
      case 'compare_sections':
        return 'Compare the main sections or pages and highlight shifts or contrasts.';
      case 'spreadsheet_explain':
        return 'Explain what the spreadsheet columns, rows, and computed figures represent.';
      case 'spreadsheet_anomalies':
        return 'Identify missing cells, duplicates, outliers, or unusual numeric values supported by the data.';
      case 'presentation_summary':
        return 'Create an executive presentation summary citing exact [Slide N] markers.';
      case 'slide_breakdown':
        return 'Summarize each slide individually while preserving exact [Slide N] references.';
      case 'custom':
      default:
        return 'Answer the user question accurately from the file content.';
    }
  }

  private taskLabel(task: FileAnalysisTask): string {
    switch (task) {
      case 'summary': return 'Summary';
      case 'explain': return 'Section Explanation';
      case 'important_info': return 'Key Information';
      case 'key_topics': return 'Key Topics';
      case 'bullets': return 'Bullet Summary';
      case 'qa_set': return 'Q&A Study Set';
      case 'entities': return 'Dates, Names & Figures';
      case 'compare_sections': return 'Section Comparison';
      case 'spreadsheet_explain': return 'Spreadsheet Explanation';
      case 'spreadsheet_anomalies': return 'Anomalies & Missing Values';
      case 'presentation_summary': return 'Presentation Summary';
      case 'slide_breakdown': return 'Slide-by-Slide Summary';
      case 'image_ocr': return 'Image OCR';
      case 'image_summary': return 'Image Summary';
      case 'image_diagram': return 'Chart & Diagram Analysis';
      case 'custom': return 'Custom Inquiry';
    }
  }

  private extractJsonObject(raw: string): Record<string, unknown> | null {
    const trimmed = raw.trim();
    const fence = trimmed.match(/```(?:json)?\s*([\s\S]*?)```/i);
    const candidate = (fence?.[1] ?? trimmed).trim();
    const first = candidate.indexOf('{');
    const last = candidate.lastIndexOf('}');
    if (first < 0 || last <= first) return null;
    try {
      const parsed = JSON.parse(candidate.slice(first, last + 1));
      return parsed && typeof parsed === 'object' && !Array.isArray(parsed)
        ? (parsed as Record<string, unknown>)
        : null;
    } catch {
      return null;
    }
  }

  private asString(value: unknown): string {
    return typeof value === 'string' ? value.trim() : '';
  }

  private asStringArray(value: unknown): string[] {
    if (!Array.isArray(value)) return [];
    return value
      .map((item) => (typeof item === 'string' ? item.trim() : ''))
      .filter(Boolean);
  }
}
