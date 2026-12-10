package com.example.writing

object WritingTemplatesData {
    val allTemplates: List<WritingTemplateItem> = listOf(
        WritingTemplateItem(
            id = "tpl_article_feature",
            title = "Structured Feature Article",
            categoryLabel = "Article",
            targetSection = WritingStudioSection.ARTICLE,
            toolType = WritingToolType.ARTICLE,
            defaultTone = "Clear & Informative",
            description = "Long-form informative layout with hook, sectioned H2 headings, examples, and conclusion.",
            starterTitle = "[Working Article Title]",
            starterBody = """# [Working Article Title]

## Introduction
[Introduce the core question, why it matters today, and what readers will learn.]

## Key Background
[Provide verified context or foundational explanation.]

## Main Insights
### Point 1: [Subheading]
[Write clear explanation with a real-world example.]

### Point 2: [Subheading]
[Add practical takeaway.]

## Conclusion
[Summarize the central idea without unsupported claims.]"""
        ),
        WritingTemplateItem(
            id = "tpl_blog_howto",
            title = "How-To Guide Blog Post",
            categoryLabel = "Blog",
            targetSection = WritingStudioSection.BLOG,
            toolType = WritingToolType.BLOG,
            defaultTone = "Conversational",
            description = "Step-by-step blog structure with meta summary placeholder and scannable steps.",
            starterTitle = "How to [Accomplish Goal]: Step-by-Step Guide",
            starterBody = """Meta Description Draft: [Write a 140–155 character plain summary of this post.]

# How to [Accomplish Goal]

[Short opening paragraph identifying who this guide is for.]

## Step 1: [First Step]
- [Action detail]

## Step 2: [Second Step]
- [Action detail]

## Common Mistakes to Avoid
- [Pitfall 1]

## Wrap-Up
[Concise closing recap and optional reader question.]"""
        ),
        WritingTemplateItem(
            id = "tpl_email_followup",
            title = "Professional Follow-Up Email",
            categoryLabel = "Email",
            targetSection = WritingStudioSection.EMAIL,
            toolType = WritingToolType.EMAIL,
            defaultTone = "Professional",
            description = "Polite follow-up after an interview, proposal, or unanswered thread.",
            starterTitle = "Follow-Up: [Topic / Meeting Name]",
            starterBody = """Subject: Following up on [Topic / Date]

Dear [Recipient Name],

I hope you are having a productive week. I wanted to follow up briefly regarding [project / proposal / conversation] from [day/date].

When convenient, could you please share an update on [next step or decision timeline]? Let me know if any additional details from my side would help.

Best regards,
[Your Name]
[Your Role / Contact Info]"""
        ),
        WritingTemplateItem(
            id = "tpl_social_launch",
            title = "Multi-Platform Product Announcement",
            categoryLabel = "Social Media",
            targetSection = WritingStudioSection.SOCIAL,
            toolType = WritingToolType.SOCIAL,
            defaultTone = "Friendly",
            description = "Hook, value summary, clear CTA, and placeholder hashtags ready for editing.",
            starterTitle = "Launch Post — [Product / Update Name]",
            starterBody = """[Hook line highlighting the problem solved]

Here is what is new in [Feature/Release]:
- [Benefit 1]
- [Benefit 2]

Try it out today: [Add link or CTA]

#ProductUpdate #Workflow #[YourNicheTag]"""
        ),
        WritingTemplateItem(
            id = "tpl_story_outline",
            title = "Short Story & Scene Blueprint",
            categoryLabel = "Story",
            targetSection = WritingStudioSection.STORY,
            toolType = WritingToolType.STORY,
            defaultTone = "Storytelling",
            description = "Three-act story outline with character motivation and sensory scene beats.",
            starterTitle = "Story Outline: [Working Story Title]",
            starterBody = """Genre: [e.g., Mystery / Slice of Life]
Main Character: [Name] — Wants [goal], faces [obstacle].

Act I — Setup
- Setting & mood: [Place, season, atmosphere]
- Inciting moment: [Event that disrupts daily routine]

Act II — Rising Tension
- First attempt fails because [reason]
- Turning point: [Discovery or choice]

Act III — Resolution
- Climax scene: [How the conflict resolves]"""
        ),
        WritingTemplateItem(
            id = "tpl_cv_honest",
            title = "Clean Chronological CV Template",
            categoryLabel = "CV & Resume",
            targetSection = WritingStudioSection.CV,
            toolType = WritingToolType.CV,
            defaultTone = "Professional",
            description = "Editable resume template using bracketed placeholders so you only include true experience.",
            starterTitle = "[Your Full Name] — [Target Role] CV",
            starterBody = """# [Your Full Name]
[City, Country] | [Email Address] | [Phone] | [Portfolio/LinkedIn URL]

## Professional Summary
[2–3 truthful sentences summarizing your actual experience and target role.]

## Core Skills
- [Skill 1], [Skill 2], [Skill 3]

## Work Experience
### [Job Title] — [Company Name] ([Start Date] – [End Date])
- [Responsibility or verified outcome you achieved]
- [Tool, process, or team collaboration example]

## Education
- [Degree / Program], [Institution Name] ([Year])"""
        ),
        WritingTemplateItem(
            id = "tpl_cover_letter",
            title = "Focused Cover Letter",
            categoryLabel = "CV & Resume",
            targetSection = WritingStudioSection.CV,
            toolType = WritingToolType.CV,
            defaultTone = "Formal",
            description = "Three-paragraph tailored cover letter matching real skills to the role.",
            starterTitle = "Cover Letter — [Target Role] at [Company]",
            starterBody = """Dear [Hiring Manager / Team],

I am writing to express my interest in the [Target Role] position at [Company Name]. With [X years/background in your verified domain], I have focused on [core strength you actually practiced].

In my previous work at [Actual Organization/Project], I contributed to [true responsibility or outcome]. I appreciate [Company Name]'s focus on [specific mission/product detail].

Thank you for your time and consideration. I would welcome the opportunity to discuss how my background aligns with your team's goals.

Sincerely,
[Your Full Name]"""
        ),
        WritingTemplateItem(
            id = "tpl_doc_meeting_summary",
            title = "Action-Oriented Meeting Summary",
            categoryLabel = "Document",
            targetSection = WritingStudioSection.DOCUMENT,
            toolType = WritingToolType.DOCUMENT,
            defaultTone = "Concise",
            description = "Structured notes for attendees, decisions, open questions, and action owners.",
            starterTitle = "Meeting Summary — [Topic] ([Date])",
            starterBody = """# Meeting Summary: [Topic]
Date: [Date]
Attendees: [Names / Roles]

## Key Discussion Points
- [Topic 1]
- [Topic 2]

## Decisions Agreed
- [Decision 1]

## Action Items
- [ ] [Task description] — Owner: [Name] — Due: [Date]

## Open Questions
- [Question needing follow-up]"""
        ),
        WritingTemplateItem(
            id = "tpl_doc_proposal",
            title = "Executive Project Proposal",
            categoryLabel = "Document",
            targetSection = WritingStudioSection.DOCUMENT,
            toolType = WritingToolType.DOCUMENT,
            defaultTone = "Professional",
            description = "Business proposal covering problem statement, scope, deliverables, and timeline.",
            starterTitle = "Project Proposal: [Initiative Name]",
            starterBody = """# Project Proposal: [Initiative Name]

## 1. Objective & Problem Statement
[Describe the challenge and measurable outcome sought.]

## 2. Proposed Approach
[Explain the solution phases concisely.]

## 3. Deliverables & Scope
- [Deliverable A]
- [Deliverable B]

## 4. Estimated Timeline & Ownership
- Phase 1 ([Dates]): [Milestone]
- Phase 2 ([Dates]): [Milestone]"""
        )
    )
}
