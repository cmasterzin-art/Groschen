package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.model.PickerChoices
import java.text.Normalizer

/** Only choices offered by the form can be assigned to a new draft. */
internal fun resolveTransactionDraftChoice(hint: String?, choices: PickerChoices, labels: List<String>): String? {
    if (hint.isNullOrBlank()) return null
    val candidates = labels.mapNotNull { label ->
        val choice = choices.choice(label)
        if (choice?.offered == false) null else DraftName(label, choice?.name ?: label, choice?.group)
    }
    return bestDraftNameMatches(hint, candidates).singleOrNull()
}

/** An unmatched merchant may be entered as a new payee. Ties and unknown transfers leave it unchanged. */
internal fun resolveTransactionDraftPayee(hint: String?, options: List<String>, transferPrefix: String): String? {
    if (hint.isNullOrBlank()) return null
    val transferLabel = transferPrefix.trimEnd()
    val isTransfer = hint.startsWith(transferLabel, ignoreCase = true)
    val name = if (isTransfer) hint.drop(transferLabel.length).trim() else hint
    if (name.isBlank()) return null
    val candidates = options.mapNotNull { label ->
        if (label.startsWith(transferPrefix) != isTransfer) null
        else DraftName(label, label.removePrefix(transferPrefix))
    }
    val matches = bestDraftNameMatches(name, candidates)
    return if (matches.isEmpty() && !isTransfer) hint else matches.singleOrNull()
}

private data class DraftName(val label: String, val name: String, val group: String? = null)

private fun bestDraftNameMatches(hint: String, candidates: List<DraftName>): List<String> {
    val exact = foldedDraftName(hint)
    val exactMatches = candidates.filter { candidate ->
        exact == foldedDraftName(candidate.label) || exact == foldedDraftName(candidate.name) ||
            candidate.group?.let { exact == foldedDraftName("$it: ${candidate.name}") } == true
    }
    if (exactMatches.isNotEmpty()) return exactMatches.map { it.label }

    val hasGroupPrefix = ':' in hint && candidates.any { it.group != null }
    val group = if (hasGroupPrefix) draftNameWords(hint.substringBefore(':')) else emptyList()
    val scopedCandidates = if (hasGroupPrefix && group.isNotEmpty()) {
        candidates.filter { it.group?.let(::draftNameWords) == group }.ifEmpty { candidates }
    } else candidates
    val query = draftNameWords(if (hasGroupPrefix) hint.substringAfter(':') else hint)
    if (query.isEmpty()) return emptyList()

    val names = scopedCandidates.map { it to draftNameWords(it.name) }
    val normalizedMatches = names.filter { (candidate, words) ->
        query == words || query == draftNameWords(candidate.label)
    }
    if (normalizedMatches.isNotEmpty()) return normalizedMatches.map { it.first.label }

    // A shorter hint may identify a longer name. Extra words in a hint may name another entity.
    return names.filter { (_, words) -> words.containsWords(query) }.map { it.first.label }
}

private val latinAccents = Regex("(\\p{sc=Latin})\\p{M}+")
private val wordSeparators = Regex("[^\\p{L}\\p{M}\\p{N}]+")

private fun foldedDraftName(value: String): String {
    val decomposed = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
    // Preserve marks that distinguish letters in other scripts, such as voiced Japanese kana.
    return Normalizer.normalize(latinAccents.replace(decomposed, "\$1"), Normalizer.Form.NFC)
}

private fun draftNameWords(value: String): List<String> =
    foldedDraftName(value).split(wordSeparators).filter(String::isNotEmpty).map(::singularDraftWord)

private fun singularDraftWord(word: String): String {
    if (!word.all { it in 'a'..'z' }) return word
    return when {
        word.length >= 5 && word.endsWith("ies") -> word.dropLast(3) + "y"
        word.length >= 5 && (word.endsWith("sses") || word.endsWith("ches") ||
            word.endsWith("shes") || word.endsWith("xes") || word.endsWith("zzes")) -> word.dropLast(2)
        word.length >= 4 && word.endsWith('s') &&
            !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is") -> word.dropLast(1)
        else -> word
    }
}

private fun List<String>.containsWords(words: List<String>): Boolean =
    asSequence().windowed(words.size).any { it == words }
