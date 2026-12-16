package hu.szujo.hucallblocker

/** A kész profilok soha nem módosítják a saját engedélyező- és tiltólistát. */
internal object ProfilePresets {
    enum class Mode(val label: String, val description: String) {
        NORMAL("Normál", "A magyar számok és mentett névjegyek átjöhetnek; az országkivételek megmaradnak."),
        STRICT("Szigorú", "A külföldi névjegykivétel és az országkivételek kikapcsolnak. A saját számlisták megmaradnak."),
        TRAVEL("Utazás", "A mentett névjegyek és a kiválasztott országok átjöhetnek. A saját számlisták megmaradnak.")
    }

    fun build(mode: Mode, current: RuleSnapshot, travel: Set<String> = emptySet()): RuleSnapshot =
        when (mode) {
            Mode.NORMAL -> current.copy(allowContacts = true)
            Mode.STRICT -> current.copy(allowContacts = false, countries = emptySet())
            Mode.TRAVEL -> {
                require(travel.isNotEmpty() && travel.all { CountryDialing.isSupported(it) })
                current.copy(allowContacts = true, countries = current.countries + travel)
            }
        }
}
