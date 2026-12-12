package com.example.domain.model

enum class SuggestedPromptIcon {
    STUDY,
    TRANSLATE,
    CODE,
    DEBUG,
    IMAGE,
    BRAINSTORM,
    SUMMARIZE,
    WEB_SEARCH,
    RESEARCH
}

data class SuggestedPromptItem(
    val id: String,
    val title: String,
    val prompt: String,
    val targetAssistant: AssistantId,
    val iconType: SuggestedPromptIcon
)

object SuggestedPromptCatalog {

    val allPrompts: List<SuggestedPromptItem> = listOf(
        SuggestedPromptItem(
            id = "friday_study_plan",
            title = "Study Plan",
            prompt = "Create a focused 2-hour study plan with active recall breaks for an upcoming exam.",
            targetAssistant = AssistantId.FRIDAY,
            iconType = SuggestedPromptIcon.STUDY
        ),
        SuggestedPromptItem(
            id = "friday_translate_polish",
            title = "Translate & Polish",
            prompt = "Draft and polish a clear, polite message in both English and Urdu.",
            targetAssistant = AssistantId.FRIDAY,
            iconType = SuggestedPromptIcon.TRANSLATE
        ),
        SuggestedPromptItem(
            id = "bigapple_cyber_art",
            title = "Generate Art",
            prompt = "/image Futuristic creative studio bathed in glowing cyan and amber glass",
            targetAssistant = AssistantId.BIGAPPLE,
            iconType = SuggestedPromptIcon.IMAGE
        ),
        SuggestedPromptItem(
            id = "bigapple_product_shot",
            title = "Product Render",
            prompt = "/image Minimalist editorial studio photo of matte black smart glasses on slate",
            targetAssistant = AssistantId.BIGAPPLE,
            iconType = SuggestedPromptIcon.IMAGE
        ),
        SuggestedPromptItem(
            id = "codder_kotlin_flow",
            title = "Kotlin Flow",
            prompt = "Write a clean Kotlin ViewModel example using StateFlow and Coroutines with error handling.",
            targetAssistant = AssistantId.CODDER,
            iconType = SuggestedPromptIcon.CODE
        ),
        SuggestedPromptItem(
            id = "codder_debug_step",
            title = "Debug Code",
            prompt = "Help me diagnose a tricky bug step-by-step and explain the root cause and clean fix.",
            targetAssistant = AssistantId.CODDER,
            iconType = SuggestedPromptIcon.DEBUG
        ),
        SuggestedPromptItem(
            id = "bolt_launch_ideas",
            title = "Launch Ideas",
            prompt = "Brainstorm 5 creative launch ideas for a new mobile app with effort and impact ratings.",
            targetAssistant = AssistantId.MMC_BOLT,
            iconType = SuggestedPromptIcon.BRAINSTORM
        ),
        SuggestedPromptItem(
            id = "bolt_explain_simple",
            title = "Explain Simply",
            prompt = "Break down a complex topic into a 3-minute clear explanation using an everyday analogy.",
            targetAssistant = AssistantId.MMC_BOLT,
            iconType = SuggestedPromptIcon.SUMMARIZE
        ),
        SuggestedPromptItem(
            id = "bolt_web_search",
            title = "Live Web Search",
            prompt = "/search Latest breakthroughs in clean energy battery storage this year",
            targetAssistant = AssistantId.MMC_BOLT,
            iconType = SuggestedPromptIcon.WEB_SEARCH
        ),
        SuggestedPromptItem(
            id = "bolt_deep_research",
            title = "Deep Research",
            prompt = "/research Compare Kotlin Multiplatform vs Flutter for mobile engineering teams",
            targetAssistant = AssistantId.MMC_BOLT,
            iconType = SuggestedPromptIcon.RESEARCH
        )
    )

    fun buildOrderedPrompts(
        selectedAssistant: AssistantId,
        isAssistantAccessible: (AssistantId) -> Boolean
    ): List<SuggestedPromptItem> {
        val selectedFirst = allPrompts.filter {
            it.targetAssistant == selectedAssistant && isAssistantAccessible(it.targetAssistant)
        }
        val otherAccessible = allPrompts.filter {
            it.targetAssistant != selectedAssistant && isAssistantAccessible(it.targetAssistant)
        }
        val lockedLater = allPrompts.filter {
            !isAssistantAccessible(it.targetAssistant)
        }
        return selectedFirst + otherAccessible + lockedLater
    }
}
