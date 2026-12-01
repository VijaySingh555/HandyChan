package net.rathour.handychan.data

/**
 * The public boards.json has no category field, so the groups the 4chan site uses are kept here.
 * Boards that are not listed fall into "Other".
 */
object Categories {
    const val JAPANESE = "Japanese culture"
    const val GAMES = "Video games"
    const val INTERESTS = "Interests"
    const val CREATIVE = "Creative"
    const val OTHER = "Other"
    const val MISC = "Miscellaneous"
    const val ADULT = "Adult"

    val order: List<String> = listOf(JAPANESE, GAMES, INTERESTS, CREATIVE, OTHER, MISC, ADULT)

    private val map: Map<String, String> by lazy {
        val m = HashMap<String, String>()
        fun put(cat: String, codes: String) {
            for (c in codes.split(' ')) if (c.isNotEmpty()) m[c] = cat
        }
        put(JAPANESE, "a c w m cgl cm f n jp vt")
        put(GAMES, "v vg vm vmg vp vr vrpg vst")
        put(INTERESTS, "co g tv k o an tg sp xs pw sci his int out toy")
        put(CREATIVE, "i po p ck ic wg lit mu fa 3 gd diy wsg qst")
        put(OTHER, "biz trv fit x adv lgbt mlp news wsr vip")
        put(MISC, "b r9k pol bant soc s4s")
        put(ADULT, "s hc hm h e u d y t hr gif aco r")
        m
    }

    fun of(code: String): String = map[code] ?: OTHER
}
