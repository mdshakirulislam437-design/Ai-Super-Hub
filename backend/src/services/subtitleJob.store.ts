import type { SubtitleTranscriptionJobDto } from '../types/subtitle.types.ts';

export interface SubtitleJobStore {
  saveJob(job: SubtitleTranscriptionJobDto): Promise<SubtitleTranscriptionJobDto>;
  getJob(userId: string, jobId: string): Promise<SubtitleTranscriptionJobDto | null>;
  updateJob(
    userId: string,
    jobId: string,
    updater: (prev: SubtitleTranscriptionJobDto) => SubtitleTranscriptionJobDto
  ): Promise<SubtitleTranscriptionJobDto>;
}

export class InMemorySubtitleJobStore implements SubtitleJobStore {
  private readonly jobs = new Map<string, SubtitleTranscriptionJobDto>();
  private readonly maxPerUser = 80;

  async saveJob(job: SubtitleTranscriptionJobDto): Promise<SubtitleTranscriptionJobDto> {
    this.jobs.set(job.jobId, job);
    const userJobs = Array.from(this.jobs.values())
      .filter((item) => item.userId === job.userId)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    if (userJobs.length > this.maxPerUser) {
      for (const stale of userJobs.slice(this.maxPerUser)) {
        this.jobs.delete(stale.jobId);
      }
    }
    return job;
  }

  async getJob(userId: string, jobId: string): Promise<SubtitleTranscriptionJobDto | null> {
    const found = this.jobs.get(jobId);
    if (!found || found.userId !== userId) return null;
    return found;
  }

  async updateJob(
    userId: string,
    jobId: string,
    updater: (prev: SubtitleTranscriptionJobDto) => SubtitleTranscriptionJobDto
  ): Promise<SubtitleTranscriptionJobDto> {
    const existing = await this.getJob(userId, jobId);
    if (!existing) {
      throw new Error(`Subtitle job ${jobId} not found for user.`);
    }
    const next = updater(existing);
    this.jobs.set(jobId, next);
    return next;
  }
}
