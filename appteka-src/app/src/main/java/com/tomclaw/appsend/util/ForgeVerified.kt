package com.tomclaw.appsend.util

/**
 * Selo Forge: our own verified-developer seal, shown only inside
 * Appteka Forge. It is NOT Appteka's official verification
 * (Profile.isVerified, granted by their server) and never claims
 * to be — the explanation card on the profile says so in plain
 * words in every shipped language.
 *
 * Honest, checkable rule — a developer carries the seal when:
 *  1. the account is the Empresa Forge account itself (Felipe Dev,
 *     author of Appteka Forge / Forge Tempo / Forge Caça-Palavras /
 *     Forge Notas on the store, user id confirmed via the public
 *     API on 20/12/2026), or
 *  2. the developer has at least one published app carrying the
 *     [forge] "Made with Sketchware Forge" marker in its real
 *     listing description (see ForgeMadeCodec).
 *
 * Nothing else grants it: no role, no follower count, no official
 * badge. If the marker check cannot run, no seal is claimed.
 */
object ForgeVerified {

    /** Empresa Forge account ids on the Appteka store. */
    private val empresaForgeUserIds = setOf(501425)

    fun isEmpresaForge(userId: Int?): Boolean =
        userId != null && userId in empresaForgeUserIds

    /** Seal next to the developer name on an app details page. */
    fun forApp(authorId: Int?, description: String?): Boolean =
        isEmpresaForge(authorId) || ForgeMadeCodec.parse(description)

    /** Seal on a developer profile page (single scroll screen). */
    fun forProfile(userId: Int?, hasForgeMadeApp: Boolean): Boolean =
        isEmpresaForge(userId) || hasForgeMadeApp

}
