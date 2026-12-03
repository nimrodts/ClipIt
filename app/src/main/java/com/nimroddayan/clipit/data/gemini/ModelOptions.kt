package com.nimroddayan.clipit.data.gemini

data class ModelOption(val id: String, val label: String, val available: Boolean) {
    /** The label without the id in brackets. */
    val name: String
        get() = label.substringBefore(" (")
}

/** Whether a model is worth choosing, best first. */
enum class ModelHealth { Works, TryLater, Untested, Fails }

/** Builds the model dropdown entries from the live list (or the built-in list when it's unavailable). */
object ModelOptions {

    fun health(option: ModelOption, result: ModelTestResult?): ModelHealth =
        when {
            !option.available -> ModelHealth.Fails
            result == null -> ModelHealth.Untested
            else -> when (result.status) {
                ModelTestStatus.WORKS -> ModelHealth.Works
                ModelTestStatus.DAILY_LIMIT, ModelTestStatus.RATE_LIMITED -> ModelHealth.TryLater
                ModelTestStatus.NO_FREE_QUOTA, ModelTestStatus.INVALID_KEY, ModelTestStatus.ERROR -> ModelHealth.Fails
            }
        }


    /** The models in their usual order within each group; empty groups are left out. */
    fun byHealth(
        options: List<ModelOption>,
        results: Map<String, ModelTestResult>,
    ): List<Pair<ModelHealth, List<ModelOption>>> =
        options.groupBy { health(it, results[it.id]) }.toSortedMap().toList()


    fun build(fetched: List<GeminiModelInfo>?, selectedId: String): List<ModelOption> {
        val options = (fetched?.filter { isUsableForExtraction(it.id) }
            ?.map { ModelOption(it.id, labelFor(it), available = true) }
            ?: GeminiModel.entries.map { ModelOption(it.modelName, it.modelName, available = true) })
            .distinctBy { it.id }
            .sortedBy { it.label.lowercase() }

        if (options.any { it.id == selectedId }) return options
        val selected = if (fetched == null) {
            ModelOption(selectedId, selectedId, available = true)
        } else {
            ModelOption(selectedId, "$selectedId (unavailable)", available = false)
        }
        return listOf(selected) + options
    }


    // Gemma rejects system instructions/JSON mode; the rest are audio, image, embedding or agent models.
    private val UNSUITABLE_MARKERS = listOf("tts", "audio", "image", "embedding", "live", "computer-use", "robotics")


    private fun isUsableForExtraction(id: String): Boolean =
        id.startsWith("gemini-") && UNSUITABLE_MARKERS.none { id.contains(it) }


    private fun labelFor(model: GeminiModelInfo): String =
        if (model.displayName == model.id) model.id else "${model.displayName} (${model.id})"
}
