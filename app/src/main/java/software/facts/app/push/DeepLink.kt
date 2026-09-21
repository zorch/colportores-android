package software.facts.app.push

import software.facts.app.core.Role

/** Where each server-side `screen` of a push lives in the app (table in MOBILE_PUSH_SETUP.md). */
object DeepLink {
    /** Key of the push's data payload, and of the intent extra a tapped notification carries. */
    const val EXTRA = "screen"

    /**
     * The navigation route for [screen], or null when it does not apply to this role (a push meant
     * for a director opened on a phone where a student has since signed in) or is unknown.
     */
    fun route(screen: String?, role: Role): String? = when (screen) {
        "pending" -> "daily-report/pending".takeIf { role.managesProgram }
        "advances" -> "manage/advances".takeIf { role.managesProgram }
        "my-reports" -> "my-reports".takeIf { !role.managesProgram }
        "scholarship" -> "account/scholarship"
        "calendar" -> "account/calendar"
        else -> null
    }

    /** The tab that owns [route], so Back from the opened screen lands somewhere sensible. */
    fun tab(route: String): String = route.substringBefore('/')
}
