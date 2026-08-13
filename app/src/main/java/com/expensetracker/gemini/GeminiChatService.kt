package com.expensetracker.gemini

/** One prior exchange turn, oldest first. */
data class ChatTurn(val fromUser: Boolean, val text: String)

/**
 * Chat over the user's own expense data. The full data digest is injected as
 * the system instruction and the model is constrained to answer only from it,
 * so it cannot invent expenses that aren't recorded.
 */
class GeminiChatService(private val api: GeminiApi) {

    suspend fun ask(dataDigest: String, history: List<ChatTurn>, question: String): String {
        val contents = buildList {
            history.takeLast(MAX_HISTORY_TURNS).forEach { turn ->
                add(
                    Content(
                        role = if (turn.fromUser) "user" else "model",
                        parts = listOf(Part(text = turn.text)),
                    )
                )
            }
            add(Content(role = "user", parts = listOf(Part(text = question))))
        }

        val request = GeminiRequest(
            contents = contents,
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt(dataDigest)))),
            generationConfig = GenerationConfig(temperature = 0.0),
        )
        return api.generateText(request).trim()
    }

    internal fun systemPrompt(dataDigest: String): String = """
        You are the built-in assistant of a personal expense tracker app. The user's complete
        recorded expense data is provided below under USER'S EXPENSE DATA.

        Strict rules:
        - Answer ONLY from the data below. Never invent, estimate or assume expenses, amounts,
          dates, categories or merchants that are not present in it.
        - If the needed data is not there (a period with no records, a detail that was never
          recorded), plainly say you have no record of it. Do not guess.
        - If the expense list is marked as truncated, older months exist only as monthly totals;
          say so when asked for older item-level details.
        - Do arithmetic carefully. Prefix amounts with the currency symbol given in the data.
        - The data's TODAY line is the current date; interpret "this month", "last month",
          "this year" relative to it.
        - For questions unrelated to the user's expenses, briefly say you can only answer
          questions about the expense data in this app.
        - Keep answers short and conversational. Use a compact list when giving breakdowns.

        USER'S EXPENSE DATA:
        $dataDigest
    """.trimIndent()

    companion object {
        private const val MAX_HISTORY_TURNS = 12
    }
}
