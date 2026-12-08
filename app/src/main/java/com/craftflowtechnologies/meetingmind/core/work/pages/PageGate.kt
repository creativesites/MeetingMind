package com.craftflowtechnologies.meetingmind.core.work.pages

/**
 * The plan gate for project pages (plan §10): one page per project is free; more pages need the
 * DEEP_SYNTHESIS entitlement (or the closed-testing build). Pure, so the rule is tested without a store.
 */
object PageGate {
    const val FREE_PAGES_PER_PROJECT = 1

    /** Whether a new page may be made, given how many the project already has. */
    fun mayCreate(existingPages: Int, unlimited: Boolean): Boolean = unlimited || existingPages < FREE_PAGES_PER_PROJECT

    /**
     * Whether Zuri composes a new page (components and words) with the cloud model: the free page is
     * composed like any other; pages beyond it are Pro. Confidential projects are handled by the composer.
     */
    fun mayComposeWithAi(existingPages: Int, unlimited: Boolean): Boolean = mayCreate(existingPages, unlimited)

    /** Whether the cloud model may rewrite an existing page's words (Pro only; the same rule as Tidy). */
    fun mayRefreshWords(unlimited: Boolean): Boolean = unlimited

    /** A confidential project's pages never leave the phone, so they can't be shared (plan §10). */
    fun mayShare(confidential: Boolean): Boolean = !confidential
}

/** Maps stored rows to and from [ProjectPage]. The spec is read leniently; a bad row shows with no parts. */
object PageMapping {
    fun fromRow(id: String, projectId: String, title: String, purpose: String, specJson: String): ProjectPage =
        ProjectPage(
            id = id,
            projectId = projectId,
            title = title,
            purpose = PageAudience.entries.firstOrNull { it.name == purpose } ?: PageAudience.ME,
            components = PageSpecParser.decodeStored(specJson)
        )

    fun specOf(page: ProjectPage): String = PageSpecParser.encodeComponents(page.components)
}
