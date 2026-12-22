package com.pishi.iweather.data

/** Bundled list for offline city search. Coordinates are city-centre approximations. */
object IranCities {
    private data class Entry(val fa: String, val en: String, val province: String, val provinceEn: String, val lat: Double, val lon: Double)

    private val entries = listOf(
        Entry("تهران", "Tehran", "تهران", "Tehran", 35.69, 51.39), Entry("مشهد", "Mashhad", "خراسان رضوی", "Razavi Khorasan", 36.30, 59.61),
        Entry("اصفهان", "Isfahan", "اصفهان", "Isfahan", 32.65, 51.67), Entry("شیراز", "Shiraz", "فارس", "Fars", 29.59, 52.58),
        Entry("تبریز", "Tabriz", "آذربایجان شرقی", "East Azerbaijan", 38.08, 46.29), Entry("کرج", "Karaj", "البرز", "Alborz", 35.83, 50.99),
        Entry("اهواز", "Ahvaz", "خوزستان", "Khuzestan", 31.32, 48.67), Entry("قم", "Qom", "قم", "Qom", 34.64, 50.88),
        Entry("کرمانشاه", "Kermanshah", "کرمانشاه", "Kermanshah", 34.31, 47.07), Entry("ارومیه", "Urmia", "آذربایجان غربی", "West Azerbaijan", 37.55, 45.08),
        Entry("رشت", "Rasht", "گیلان", "Gilan", 37.28, 49.59), Entry("زاهدان", "Zahedan", "سیستان و بلوچستان", "Sistan and Baluchestan", 29.50, 60.86),
        Entry("همدان", "Hamadan", "همدان", "Hamadan", 34.80, 48.51), Entry("کرمان", "Kerman", "کرمان", "Kerman", 30.28, 57.08),
        Entry("یزد", "Yazd", "یزد", "Yazd", 31.90, 54.36), Entry("اردبیل", "Ardabil", "اردبیل", "Ardabil", 38.25, 48.29),
        Entry("بندرعباس", "Bandar Abbas", "هرمزگان", "Hormozgan", 27.19, 56.28), Entry("اراک", "Arak", "مرکزی", "Markazi", 34.09, 49.69),
        Entry("زنجان", "Zanjan", "زنجان", "Zanjan", 36.68, 48.49), Entry("سنندج", "Sanandaj", "کردستان", "Kurdistan", 35.31, 47.00),
        Entry("قزوین", "Qazvin", "قزوین", "Qazvin", 36.28, 50.00), Entry("خرم‌آباد", "Khorramabad", "لرستان", "Lorestan", 33.49, 48.36),
        Entry("گرگان", "Gorgan", "گلستان", "Golestan", 36.84, 54.44), Entry("ساری", "Sari", "مازندران", "Mazandaran", 36.56, 53.06),
        Entry("بجنورد", "Bojnord", "خراسان شمالی", "North Khorasan", 37.47, 57.33), Entry("بوشهر", "Bushehr", "بوشهر", "Bushehr", 28.92, 50.84),
        Entry("بیرجند", "Birjand", "خراسان جنوبی", "South Khorasan", 32.87, 59.22), Entry("ایلام", "Ilam", "ایلام", "Ilam", 33.64, 46.42),
        Entry("شهرکرد", "Shahrekord", "چهارمحال و بختیاری", "Chaharmahal and Bakhtiari", 32.33, 50.86), Entry("سمنان", "Semnan", "سمنان", "Semnan", 35.58, 53.39),
        Entry("یاسوج", "Yasuj", "کهگیلویه و بویراحمد", "Kohgiluyeh and Boyer-Ahmad", 30.67, 51.59), Entry("آبادان", "Abadan", "خوزستان", "Khuzestan", 30.34, 48.30),
        Entry("دزفول", "Dezful", "خوزستان", "Khuzestan", 32.38, 48.40), Entry("کاشان", "Kashan", "اصفهان", "Isfahan", 33.99, 51.44),
        Entry("سبزوار", "Sabzevar", "خراسان رضوی", "Razavi Khorasan", 36.21, 57.68), Entry("نیشابور", "Neyshabur", "خراسان رضوی", "Razavi Khorasan", 36.21, 58.80),
        Entry("بابل", "Babol", "مازندران", "Mazandaran", 36.55, 52.68), Entry("آمل", "Amol", "مازندران", "Mazandaran", 36.47, 52.35),
        Entry("رامسر", "Ramsar", "مازندران", "Mazandaran", 36.90, 50.66), Entry("انزلی", "Anzali", "گیلان", "Gilan", 37.47, 49.46),
        Entry("کیش", "Kish", "هرمزگان", "Hormozgan", 26.54, 53.98), Entry("قشم", "Qeshm", "هرمزگان", "Hormozgan", 26.95, 56.27),
        Entry("چابهار", "Chabahar", "سیستان و بلوچستان", "Sistan and Baluchestan", 25.29, 60.64), Entry("مراغه", "Maragheh", "آذربایجان شرقی", "East Azerbaijan", 37.39, 46.24),
        Entry("سقز", "Saqqez", "کردستان", "Kurdistan", 36.25, 46.27), Entry("مریوان", "Marivan", "کردستان", "Kurdistan", 35.52, 46.18),
    )

    /** Folds Arabic/Persian letter variants, half-spaces and case so typing differences still match. */
    fun normalize(text: String): String = text.trim().lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace("\u200C", "").replace(" ", "")

    fun search(query: String, fa: Boolean): List<City> {
        val q = normalize(query)
        if (q.length < 2) return emptyList()
        // Rank exact name matches first, then prefix matches, then substring matches
        // (stable within a tier), so «کرمان» beats «کرمانشاه» for the query «کرمان».
        return entries.filter { normalize(it.fa).contains(q) || normalize(it.en).contains(q) }
            .sortedBy {
                when {
                    normalize(it.fa) == q || normalize(it.en) == q -> 0
                    normalize(it.fa).startsWith(q) || normalize(it.en).startsWith(q) -> 1
                    else -> 2
                }
            }
            .take(5)
            .map {
                City(if (fa) it.fa else it.en, if (fa) "ایران" else "Iran", if (fa) it.province else it.provinceEn, it.lat, it.lon)
            }
    }

    /** Bundled entry for [city]: exact fa/en name match first, else coordinates within ~0.15°. */
    private fun entryFor(city: City): Entry? {
        val name = normalize(city.name)
        return entries.firstOrNull { normalize(it.fa) == name || normalize(it.en) == name }
            ?: entries.firstOrNull {
                kotlin.math.abs(it.lat - city.latitude) < 0.15 &&
                    kotlin.math.abs(it.lon - city.longitude) < 0.15
            }
    }

    /** True when the stored name is the bundled fa or en name (not a user rename). */
    fun hasBundledName(city: City): Boolean {
        val name = normalize(city.name)
        return entries.any { normalize(it.fa) == name || normalize(it.en) == name }
    }

    /**
     * Display name in the UI language for bundled cities (popular list, offline
     * search, favorites saved from them), whose stored name may be Persian while
     * the UI is English or vice versa. Stored/persisted names are never changed.
     * With [keepCustomName], a user-renamed favorite keeps its custom name.
     * Unmatched cities keep their stored name.
     */
    fun displayName(city: City, fa: Boolean, keepCustomName: Boolean = false): String {
        if (keepCustomName && !hasBundledName(city)) return city.name
        val entry = entryFor(city) ?: return city.name
        return if (fa) entry.fa else entry.en
    }

    /** "Province, Country" subtitle in the UI language; unmatched cities keep stored parts. */
    fun displaySubtitle(city: City, fa: Boolean): String {
        val entry = entryFor(city)
        val parts = if (entry != null) {
            if (fa) listOf(entry.province, "ایران") else listOf(entry.provinceEn, "Iran")
        } else {
            listOf(city.admin1, city.country)
        }
        return parts.filter { it.isNotBlank() }.joinToString(if (fa) "، " else ", ")
    }
}
