package com.tomclaw.appsend.util

/**
 * Extra listing data that travels inside the description, like the
 * support block (see [SupportContactsCodec]): the Appteka API has no
 * tag-write field and no developer-reply field, so both are delimited,
 * human-readable blocks at the end of the description:
 *
 * ```
 * [forge]sketchware-forge[/forge]
 *
 * [resposta]
 * Obrigado pelo retorno! A correção já está na próxima versão.
 * [/resposta]
 * ```
 *
 * In the official Appteka app the blocks are plain text at the end of
 * the description; Appteka Forge parses them, hides them from the
 * description and renders them properly (home section + seal, reply
 * card). Each codec only touches its own block, so appending one
 * preserves the others.
 */
object ForgeMadeCodec {

    /** Tag/marker value identifying apps made with Sketchware Forge. */
    const val TAG = "sketchware-forge"

    private val blockRegex = Regex(
        """\[\s*forge\s*]\s*sketchware-forge\s*\[\s*/\s*forge\s*]""",
        RegexOption.IGNORE_CASE
    )

    /** True when the description carries the Sketchware Forge marker. */
    fun parse(description: String?): Boolean =
        description?.let { blockRegex.containsMatchIn(it) } == true

    /** Description without the Sketchware Forge marker. */
    fun strip(description: String?): String =
        description.orEmpty().replace(blockRegex, "").trim()

    /**
     * Description with exactly one marker appended when [madeWithForge]
     * (any old marker is removed first), or with no marker when off.
     */
    fun append(description: String, madeWithForge: Boolean): String {
        val base = strip(description)
        if (!madeWithForge) return base
        val block = "[forge]$TAG[/forge]"
        return if (base.isEmpty()) block else "$base\n\n$block"
    }

}

object DeveloperReplyCodec {

    private val blockRegex = Regex(
        """\[\s*(?:resposta|developer-reply)\s*](.*?)\[\s*/\s*(?:resposta|developer-reply)\s*]""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Block tags typed inside the reply itself would break the block;
    // they are dropped on save.
    private val tagRegex = Regex(
        """\[\s*/?\s*(?:resposta|developer-reply|forge|suporte|support)\s*]""",
        RegexOption.IGNORE_CASE
    )

    /**
     * The developer's single reply to reviews, or empty when there is
     * no block. The API has no per-review reply, so this is one reply
     * text per app, shown under the reviews area.
     */
    fun parse(description: String?): String =
        description?.let { blockRegex.find(it)?.groupValues?.get(1) }
            ?.trim()
            .orEmpty()

    /** Description without the developer-reply block. */
    fun strip(description: String?): String =
        description.orEmpty().replace(blockRegex, "").trim()

    /**
     * Description with exactly one fresh reply block appended (any old
     * block is removed first). No block is added when the reply is
     * blank. Support and Forge blocks already in [description] are
     * preserved.
     */
    fun append(description: String, reply: String): String {
        val base = strip(description)
        val clean = reply.replace(tagRegex, "").trim()
        if (clean.isEmpty()) return base
        val block = "[resposta]\n$clean\n[/resposta]"
        return if (base.isEmpty()) block else "$base\n\n$block"
    }

}

object ListingDescriptionCodec {

    /** Description with every Forge block (support, marker, reply) removed. */
    fun stripAll(description: String?): String =
        DeveloperReplyCodec.strip(
            ForgeMadeCodec.strip(
                SupportContactsCodec.strip(description)
            )
        )

    /**
     * Full listing description for submission: the plain text followed
     * by the support, Sketchware Forge marker and developer-reply
     * blocks, each present only when set.
     */
    fun compose(
        description: String,
        support: SupportContacts,
        madeWithForge: Boolean,
        developerReply: String,
    ): String {
        var result = SupportContactsCodec.append(stripAll(description), support)
        result = ForgeMadeCodec.append(result, madeWithForge)
        result = DeveloperReplyCodec.append(result, developerReply)
        return result
    }

}
