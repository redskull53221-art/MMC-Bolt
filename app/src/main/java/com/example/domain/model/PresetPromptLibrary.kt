package com.example.domain.model

import java.util.Locale

enum class PromptLibraryCategory(
    val label: String,
    val subtitle: String,
    val folderName: String
) {
    ALL(
        label = "All",
        subtitle = "Every homework help & coding template",
        folderName = ChatFolderDefaults.DEFAULT_FOLDER
    ),
    HOMEWORK(
        label = "Homework Help",
        subtitle = "Math solver, science tutor, essays, flashcards & study guides",
        folderName = "Homework"
    ),
    CODING(
        label = "Coding Templates",
        subtitle = "Kotlin/Compose, debugging, REST APIs, SQL & unit tests",
        folderName = "Coding"
    )
}

enum class PresetTemplateIcon {
    MATH,
    SCIENCE,
    WRITING,
    FLASHCARDS,
    READING,
    TRANSLATE,
    HISTORY,
    SCHEDULE,
    DEBUG,
    COMPOSE_UI,
    ARCHITECTURE,
    API,
    SQL,
    TEST_SUITE,
    FRONTEND,
    REFACTOR
}

data class PresetPromptTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: PromptLibraryCategory,
    val subjectTag: String,
    val preferredAssistant: AssistantId,
    val fallbackAssistant: AssistantId = AssistantId.FRIDAY,
    val icon: PresetTemplateIcon,
    val promptTemplate: String,
    val inputHint: String,
    val recommendedThinking: Boolean = false,
    val recommendedWebSearch: Boolean = false
)

object PresetPromptLibrary {

    val allTemplates: List<PresetPromptTemplate> = listOf(
        // --- HOMEWORK HELP PRESETS (8) ---
        PresetPromptTemplate(
            id = "hw_math_solver",
            title = "Step-by-Step Math Solver",
            subtitle = "Solve algebra, calculus, or geometry step-by-step and verify every line.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Math",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.MATH,
            promptTemplate = "Act as my step-by-step math tutor. Solve the problem cleanly, explain the rule used at each step, and finish with a quick verification check. If no specific equation is provided below, start with an illustrative quadratic or calculus example and invite me to paste mine.",
            inputHint = "Optional: paste your math problem or equation (e.g. 2x^2 - 7x + 3 = 0)",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "hw_science_tutor",
            title = "Physics & Chemistry Tutor",
            subtitle = "Break down formulas, SI units, reaction steps, and intuition clearly.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Science",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.SCIENCE,
            promptTemplate = "Explain this physics or chemistry concept/problem clearly: list known quantities with units, state the governing formula or law, solve step-by-step, and give a real-world intuition check. If no topic is listed below, wait cleanly after giving a concise example on conservation of energy and ask for my question.",
            inputHint = "Optional: topic or problem (e.g. Newton's 2nd law, stoichiometry, Ohm's law)",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "hw_essay_outline",
            title = "Essay Thesis & Outline",
            subtitle = "Craft a strong thesis statement, structured body points, and counterargument.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Writing",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.WRITING,
            promptTemplate = "Help me build a high-scoring essay blueprint with: (1) 2 compelling thesis statement options, (2) a structured 4-part paragraph outline with topic sentences, (3) key supporting evidence ideas, and (4) a thoughtful counterargument & rebuttal. If I didn't include a prompt below, outline a sample argumentative essay and ask for my topic & word limit.",
            inputHint = "Optional: essay topic, prompt, or target word count"
        ),
        PresetPromptTemplate(
            id = "hw_flashcards_quiz",
            title = "Flashcards & Practice Quiz",
            subtitle = "Turn any subject or attached notes into active-recall Q&A and MCQs.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Exam Prep",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.FLASHCARDS,
            promptTemplate = "Create an active-recall study set containing 6 crisp question-and-answer flashcards followed by 4 multiple-choice exam questions (with answer key and brief explanations at the bottom). If no specific topic is attached or entered below, build a sample cell biology revision quiz and invite my subject.",
            inputHint = "Optional: chapter name, exam subject, or paste notes"
        ),
        PresetPromptTemplate(
            id = "hw_reading_summary",
            title = "Chapter & PDF Study Guide",
            subtitle = "Distill readings or attached PDF/DOCX files into key concepts and glossary.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Reading",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.READING,
            promptTemplate = "Summarize my attached document or study text into: (1) 5 core takeaways, (2) a concise vocabulary/definition table, (3) cause-and-effect or comparison highlights, and (4) 3 likely exam questions. If nothing is pasted below, tell me how to drop my PDF/text and demonstrate using a mini structured format.",
            inputHint = "Optional: paste chapter text or name the attached file"
        ),
        PresetPromptTemplate(
            id = "hw_language_coach",
            title = "Translation & Grammar Fix",
            subtitle = "Translate cleanly (English, Urdu & more) and explain grammar corrections.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Languages",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.TRANSLATE,
            promptTemplate = "Act as my bilingual writing & translation coach (English ↔ Urdu or specified language). Polish grammar, tone, and clarity, then provide a bullet list explaining the key grammar improvements. If no draft is supplied below, share a polished formal vs everyday example and invite my sentence.",
            inputHint = "Optional: paste sentence/paragraph and target language"
        ),
        PresetPromptTemplate(
            id = "hw_history_factcheck",
            title = "History & Citation Check",
            subtitle = "Verify timelines, primary events, and sources using live web search.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "History",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.HISTORY,
            promptTemplate = "Research this historical event, figure, or policy question using live web search: summarize chronological dates, root causes, key turning points, lasting impact, and cite reliable educational sources. If no topic is listed below, walk through a quick fact-checked summary of the Industrial Revolution and ask what topic I need next.",
            inputHint = "Optional: event, year, historical figure, or research claim",
            recommendedWebSearch = true
        ),
        PresetPromptTemplate(
            id = "hw_study_schedule",
            title = "2-Hour Exam Study Plan",
            subtitle = "Build a timed Pomodoro block schedule with active recall checkpoints.",
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Planning",
            preferredAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.SCHEDULE,
            promptTemplate = "Design a realistic, focused 2-hour exam preparation plan broken into 25-minute active study blocks and 5-minute breaks, including specific techniques (blurting, practice problems, spaced recall) tailored to my subjects. If no subjects are listed below, generate a balanced STEM + Writing study template I can customize.",
            inputHint = "Optional: subjects, exam date, or weak topics"
        ),

        // --- CODING TEMPLATES (8) ---
        PresetPromptTemplate(
            id = "code_debug_rootcause",
            title = "Debug Error & Root Cause",
            subtitle = "Analyze stacktraces or buggy code and produce a minimal verified fix.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Debug",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.DEBUG,
            promptTemplate = "Diagnose the bug or exception systematically: (1) identify the exact root cause, (2) explain why the failure happens at runtime/compile time, (3) provide a clean, minimal code fix, and (4) list edge-case checks to prevent regressions. If no snippet or error log is provided below, outline a crisp debugging checklist for Kotlin/Android & JS and invite my stacktrace.",
            inputHint = "Optional: paste error stacktrace, logcat, or buggy snippet",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "code_compose_screen",
            title = "Jetpack Compose Screen",
            subtitle = "Scaffold an M3 Compose UI component with state hoisting and preview.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Kotlin",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.COMPOSE_UI,
            promptTemplate = "Write a production-ready Jetpack Compose Material 3 composable following unidirectional data flow (state + callbacks), 48dp accessible touch targets, LazyColumn keys, and clean theme colors (no hardcoded colors if avoidable). Include brief usage notes. If no screen description is provided below, build a clean Task Tracker card list component.",
            inputHint = "Optional: describe the screen or UI component you need",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "code_viewmodel_flow",
            title = "MVVM ViewModel & StateFlow",
            subtitle = "Clean Kotlin ViewModel with UiState sealed interface & Coroutines.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Kotlin",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.ARCHITECTURE,
            promptTemplate = "Generate a clean Android MVVM Kotlin template with a sealed UiState interface (Loading, Success, Error), MutableStateFlow/StateFlow exposure, CancellationException-safe coroutine error handling, and concise repository abstraction. Tailor it to any feature described below (or default to a User Profile & Sync ViewModel).",
            inputHint = "Optional: feature or data entity name (e.g. Orders, Habits)",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "code_rest_api",
            title = "REST API & Validation",
            subtitle = "Create a typed endpoint/client with validation and status error handling.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "API",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.API,
            promptTemplate = "Write a clean REST API template (either Ktor/Retrofit Android client or TypeScript Express/Node handler as requested below) featuring strict input validation, proper HTTP status mapping, structured JSON error responses, and timeout handling. If no stack is mentioned below, provide an idiomatic Retrofit + Kotlin Serialization service template.",
            inputHint = "Optional: endpoint route, payload fields, or stack (Ktor, Node, FastAPI)"
        ),
        PresetPromptTemplate(
            id = "code_sql_optimizer",
            title = "SQL Schema & Query Helper",
            subtitle = "Design normalized SQL/Room tables, indexes, and fast JOIN queries.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "SQL",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.SQL,
            promptTemplate = "Help with SQL / Room database design: provide normalized CREATE TABLE statements with foreign keys and strategic indexes, plus common parameterized queries (pagination, aggregation, full-text search) avoiding N+1 lookups. Tailor to any schema or slow query below (or demonstrate an e-commerce Orders & Items schema).",
            inputHint = "Optional: tables, query goal, or SQL dialect (SQLite/Room/Postgres)",
            recommendedThinking = true
        ),
        PresetPromptTemplate(
            id = "code_unit_tests",
            title = "Unit Tests & Edge Cases",
            subtitle = "Generate JUnit tests covering happy paths, boundary cases & failures.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Testing",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.TEST_SUITE,
            promptTemplate = "Write comprehensive unit tests (JUnit4 + kotlinx-coroutines-test or requested framework) using lightweight fake dependencies instead of brittle mocks, testing happy paths, empty/boundary inputs, concurrency, and failure states. Tailor to the class or function below (or provide a clean repository test template).",
            inputHint = "Optional: paste function/class or specify test framework"
        ),
        PresetPromptTemplate(
            id = "code_web_component",
            title = "Responsive HTML/CSS/JS UI",
            subtitle = "Build a clean, previewable interactive page for CODDER Workspace.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Frontend",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.FRONTEND,
            promptTemplate = "Build a clean, modern, responsive single-file HTML/CSS/JS component with semantic markup, accessible contrast, smooth CSS transitions, and mobile-first layout so it can be previewed cleanly in CODDER Code Workspace. Tailor it to any UI idea below (or create a sleek SaaS pricing comparison card grid).",
            inputHint = "Optional: widget or landing section idea (e.g. Portfolio Hero, Calculator)"
        ),
        PresetPromptTemplate(
            id = "code_review_refactor",
            title = "Code Review & Refactor",
            subtitle = "Spot readability, complexity, memory & concurrency improvements.",
            category = PromptLibraryCategory.CODING,
            subjectTag = "Refactor",
            preferredAssistant = AssistantId.CODDER,
            fallbackAssistant = AssistantId.FRIDAY,
            icon = PresetTemplateIcon.REFACTOR,
            promptTemplate = "Perform a senior-engineer code review: (1) highlight correctness, security, or concurrency bugs, (2) identify unnecessary complexity or allocations, and (3) output a cleanly refactored version preserving behavior. If no code is pasted below, summarize top clean-code refactoring patterns in Kotlin with before/after snippets and invite my file.",
            inputHint = "Optional: paste code snippet to review & refactor",
            recommendedThinking = true
        )
    )

    fun filterTemplates(
        category: PromptLibraryCategory = PromptLibraryCategory.ALL,
        query: String = "",
        subjectTag: String? = null
    ): List<PresetPromptTemplate> {
        val cleanQuery = query.trim().lowercase(Locale.US)
        val cleanTag = subjectTag?.trim()?.takeIf { it.isNotBlank() && !it.equals("All", ignoreCase = true) }

        return allTemplates.filter { item ->
            val matchesCategory = category == PromptLibraryCategory.ALL || item.category == category
            val matchesTag = cleanTag == null || item.subjectTag.equals(cleanTag, ignoreCase = true)
            val matchesQuery = cleanQuery.isBlank() ||
                item.title.lowercase(Locale.US).contains(cleanQuery) ||
                item.subtitle.lowercase(Locale.US).contains(cleanQuery) ||
                item.subjectTag.lowercase(Locale.US).contains(cleanQuery) ||
                item.promptTemplate.lowercase(Locale.US).contains(cleanQuery)
            matchesCategory && matchesTag && matchesQuery
        }
    }

    fun subjectTagsFor(category: PromptLibraryCategory): List<String> =
        allTemplates
            .filter { category == PromptLibraryCategory.ALL || it.category == category }
            .map { it.subjectTag }
            .distinct()

    fun resolveAssistantForTemplate(
        template: PresetPromptTemplate,
        isAssistantAccessible: (AssistantId) -> Boolean
    ): AssistantId = when {
        isAssistantAccessible(template.preferredAssistant) -> template.preferredAssistant
        isAssistantAccessible(template.fallbackAssistant) -> template.fallbackAssistant
        else -> AssistantId.FRIDAY
    }

    fun composeFinalPrompt(
        template: PresetPromptTemplate,
        customInput: String
    ): String {
        val trimmedInput = customInput.trim()
        return if (trimmedInput.isBlank()) {
            "${template.title}\n\n${template.promptTemplate}"
        } else {
            "${template.title}\n\n${template.promptTemplate}\n\nTask Input / Context:\n$trimmedInput"
        }
    }
}
