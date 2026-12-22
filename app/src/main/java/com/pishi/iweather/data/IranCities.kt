package com.pishi.iweather.data

/** Bundled list for offline city search. Coordinates are city-centre approximations. */
object IranCities {
    private data class Entry(val fa: String, val en: String, val province: String, val lat: Double, val lon: Double)

    private val entries = listOf(
        Entry("تهران", "Tehran", "تهران", 35.69, 51.39), Entry("مشهد", "Mashhad", "خراسان رضوی", 36.30, 59.61),
        Entry("اصفهان", "Isfahan", "اصفهان", 32.65, 51.67), Entry("شیراز", "Shiraz", "فارس", 29.59, 52.58),
        Entry("تبریز", "Tabriz", "آذربایجان شرقی", 38.08, 46.29), Entry("کرج", "Karaj", "البرز", 35.83, 50.99),
        Entry("اهواز", "Ahvaz", "خوزستان", 31.32, 48.67), Entry("قم", "Qom", "قم", 34.64, 50.88),
        Entry("کرمانشاه", "Kermanshah", "کرمانشاه", 34.31, 47.07), Entry("ارومیه", "Urmia", "آذربایجان غربی", 37.55, 45.08),
        Entry("رشت", "Rasht", "گیلان", 37.28, 49.59), Entry("زاهدان", "Zahedan", "سیستان و بلوچستان", 29.50, 60.86),
        Entry("همدان", "Hamadan", "همدان", 34.80, 48.51), Entry("کرمان", "Kerman", "کرمان", 30.28, 57.08),
        Entry("یزد", "Yazd", "یزد", 31.90, 54.36), Entry("اردبیل", "Ardabil", "اردبیل", 38.25, 48.29),
        Entry("بندرعباس", "Bandar Abbas", "هرمزگان", 27.19, 56.28), Entry("اراک", "Arak", "مرکزی", 34.09, 49.69),
        Entry("زنجان", "Zanjan", "زنجان", 36.68, 48.49), Entry("سنندج", "Sanandaj", "کردستان", 35.31, 47.00),
        Entry("قزوین", "Qazvin", "قزوین", 36.28, 50.00), Entry("خرم‌آباد", "Khorramabad", "لرستان", 33.49, 48.36),
        Entry("گرگان", "Gorgan", "گلستان", 36.84, 54.44), Entry("ساری", "Sari", "مازندران", 36.56, 53.06),
        Entry("بجنورد", "Bojnord", "خراسان شمالی", 37.47, 57.33), Entry("بوشهر", "Bushehr", "بوشهر", 28.92, 50.84),
        Entry("بیرجند", "Birjand", "خراسان جنوبی", 32.87, 59.22), Entry("ایلام", "Ilam", "ایلام", 33.64, 46.42),
        Entry("شهرکرد", "Shahrekord", "چهارمحال و بختیاری", 32.33, 50.86), Entry("سمنان", "Semnan", "سمنان", 35.58, 53.39),
        Entry("یاسوج", "Yasuj", "کهگیلویه و بویراحمد", 30.67, 51.59), Entry("آبادان", "Abadan", "خوزستان", 30.34, 48.30),
        Entry("دزفول", "Dezful", "خوزستان", 32.38, 48.40), Entry("کاشان", "Kashan", "اصفهان", 33.99, 51.44),
        Entry("سبزوار", "Sabzevar", "خراسان رضوی", 36.21, 57.68), Entry("نیشابور", "Neyshabur", "خراسان رضوی", 36.21, 58.80),
        Entry("بابل", "Babol", "مازندران", 36.55, 52.68), Entry("آمل", "Amol", "مازندران", 36.47, 52.35),
        Entry("رامسر", "Ramsar", "مازندران", 36.90, 50.66), Entry("انزلی", "Anzali", "گیلان", 37.47, 49.46),
        Entry("کیش", "Kish", "هرمزگان", 26.54, 53.98), Entry("قشم", "Qeshm", "هرمزگان", 26.95, 56.27),
        Entry("چابهار", "Chabahar", "سیستان و بلوچستان", 25.29, 60.64), Entry("مراغه", "Maragheh", "آذربایجان شرقی", 37.39, 46.24),
        Entry("سقز", "Saqqez", "کردستان", 36.25, 46.27), Entry("مریوان", "Marivan", "کردستان", 35.52, 46.18),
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
                City(if (fa) it.fa else it.en, if (fa) "ایران" else "Iran", if (fa) it.province else "", it.lat, it.lon)
            }
    }
}
