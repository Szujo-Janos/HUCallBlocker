package hu.szujo.hucallblocker

/**
 * A saját számlistákkal közös normalizálás. A nem egyértelmű
 * vagy hibás alakú számokat nem tiltjuk automatikusan.
 */
object ForeignNumberClassifier {
    enum class Classification { HUNGARIAN, FOREIGN, UNKNOWN }

    fun classify(raw: String?): Classification {
        val number = NumberRules.normalize(raw) ?: return Classification.UNKNOWN
        return if (number.startsWith("+36")) Classification.HUNGARIAN
        else Classification.FOREIGN
    }
}
