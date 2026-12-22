package com.pishi.iweather.util

/**
 * Second string table. [AppStrings] is a data class already close to the JVM limit of
 * constructor parameters, so newer texts live here as properties instead.
 */
class XStrings(private val fa: Boolean, private val digits: DigitKind = if (fa) DigitKind.PERSIAN else DigitKind.LATIN) {
    private fun t(f: String, e: String) = Digits.apply(if (fa) f else e, digits)

    // weather summary
    val summaryTitle get() = t("🗒️ خلاصهٔ امروز", "🗒️ Today in short")
    val sameAsYesterday get() = t("تقریباً هم‌دمای دیروز در همین ساعت", "About the same as yesterday at this hour")
    fun warmerThanYesterday(d: String) = t("$d گرم‌تر از دیروز در همین ساعت", "$d warmer than yesterday at this hour")
    fun coolerThanYesterday(d: String) = t("$d خنک‌تر از دیروز در همین ساعت", "$d cooler than yesterday at this hour")
    fun bestTime(clock: String) = t("بهترین ساعت برای بیرون رفتن: حدود $clock", "Best time to go outside: around $clock")
    val carWash get() = t("مناسب بودن برای کارواش", "Car-wash suitability")
    val oldData get() = t("⚠️ این داده بیش از ۶ ساعت قدیمی است", "⚠️ This data is more than 6 hours old")

    // feels-like reason (CUR-02)
    val feelsReasonWind get() = t("به‌خاطر باد سردتر حس می‌شود", "Wind makes it feel colder")
    val feelsReasonHumidityCold get() = t("هوای مرطوب سردتر حس می‌شود", "Damp air makes it feel colder")
    val feelsReasonHumidityWarm get() = t("به‌خاطر رطوبت گرم‌تر حس می‌شود", "Humidity makes it feel warmer")
    val feelsReasonSun get() = t("به‌خاطر آفتاب گرم‌تر حس می‌شود", "Sunshine makes it feel warmer")

    // nowcast
    val nowcastTitle get() = t("🌧️ دو ساعت آینده", "🌧️ Next 2 hours")
    fun rainStops(m: String) = t("بارش حدود $m دقیقهٔ دیگر قطع می‌شود", "Precipitation stops in about $m min")
    val rainContinues get() = t("بارش در دو ساعت آینده ادامه دارد", "Precipitation continues for the next 2 hours")
    fun rainStarts(m: String) = t("بارش حدود $m دقیقهٔ دیگر شروع می‌شود", "Precipitation starts in about $m min")
    val noRainSoon get() = t("در دو ساعت آینده بارشی پیش‌بینی نشده", "No precipitation expected in the next 2 hours")
    val modelNote get() = t("برآورد مدل؛ در بیشتر مناطق از دادهٔ ساعتی درون‌یابی می‌شود", "Model estimate; interpolated from hourly data in most regions")

    // hourly
    val mTemp get() = t("دما", "Temp")
    val mFeels get() = t("احساسی", "Feels")
    val mRain get() = t("بارش", "Rain")
    val mWind get() = t("باد", "Wind")
    val mGust get() = t("تندباد", "Gusts")
    val mHumidity get() = t("رطوبت", "Humidity")
    val mUv get() = t("UV", "UV")
    val mPressure get() = t("فشار", "Pressure")
    val mVisibility get() = t("دید", "Visibility")
    val tapHour get() = t("برای جزئیات روی هر ساعت بزن", "Tap an hour for details")
    val now get() = t("الآن", "Now")
    val precip24Title get() = t("بارش ۲۴ ساعت آینده", "Precipitation, next 24 hours")
    fun rainProbability(p: String) = t("احتمال بارش: $p", "Rain probability: $p")
    fun expectedPrecip(v: String) = t("مقدار مورد انتظار: $v", "Expected: $v")
    val precipChance get() = t("احتمال بارش", "chance of precipitation")

    // wind
    val windTitle get() = t("🧭 باد", "🧭 Wind")
    fun beaufort(n: String) = t("بوفورت $n", "Beaufort $n")
    val north get() = t("ش", "N")
    val east get() = t("ق", "E")
    val south get() = t("ج", "S")
    val west get() = t("غ", "W")

    // advanced metrics
    val advancedTitle get() = t("🔬 بخش پیشرفته", "🔬 Advanced")
    val show get() = t("نمایش", "Show")
    val hide get() = t("بستن", "Hide")
    val pressure24 get() = t("روند فشار ۲۴ ساعت آینده", "Pressure, next 24 h")
    val past24 get() = t("بارش ۲۴ ساعت گذشته", "Precipitation, last 24 h")
    val next24 get() = t("بارش ۲۴ ساعت آینده", "Precipitation, next 24 h")
    val snowfall24 get() = t("برف ۲۴ ساعت آینده", "Snowfall, next 24 h")
    val uvPeak get() = t("اوج UV امروز", "UV peak today")
    val uvProtect get() = t("در ساعت اوج، ضدآفتاب و سایه", "Use sunscreen and shade around the peak")
    val cloudLayers get() = t("ابر پایین / میانی / بالا", "Cloud low / mid / high")
    val snowDepth get() = t("عمق برف", "Snow depth")
    val freezing get() = t("ارتفاع سطح انجماد", "Freezing level")
    val soil get() = t("دمای سطح خاک", "Soil surface temperature")
    val cape get() = t("انرژی همرفتی (CAPE)", "Convective energy (CAPE)")
    val dewDry get() = t("هوای خشک", "Dry air")
    val dewComfortable get() = t("رطوبت راحت", "Comfortable humidity")
    val dewHumid get() = t("کمی شرجی", "Humid")
    val dewMuggy get() = t("بسیار شرجی", "Muggy")
    val comfortNote get() = t("وضعیت رطوبت", "Humidity comfort")
    val meters get() = t("متر", "m")

    // air
    val dominant get() = t("آلایندهٔ غالب", "Dominant pollutant")
    val aqiHourly get() = t("AQI ساعت‌های آینده", "AQI, coming hours")
    val aqiDaily get() = t("بیشینهٔ AQI روزها", "Daily peak AQI")
    val pollen get() = t("گردهٔ گیاهان (دانه در m³)", "Pollen (grains/m³)")
    val aod get() = t("عمق نوری ریزگرد (AOD)", "Aerosol optical depth")

    // sun and moon
    val golden get() = t("ساعت طلایی عصر", "Evening golden hour")
    val blue get() = t("ساعت آبی عصر", "Evening blue hour")
    val moonrise get() = t("طلوع ماه", "Moonrise")
    val moonset get() = t("غروب ماه", "Moonset")

    // daily
    val dayParts get() = t("بخش‌های روز", "Through the day")
    val night get() = t("شب", "Night")
    val morning get() = t("صبح", "Morning")
    val afternoon get() = t("ظهر", "Afternoon")
    val evening get() = t("عصر", "Evening")
    val lowConfidence get() = t("پیش‌بینی بیش از ۷ روز بعد اطمینان کمتری دارد", "Forecasts more than 7 days ahead are less certain")

    // general actions
    val refresh get() = t("🔄 به‌روزرسانی", "🔄 Refresh")
    val share get() = t("📤 اشتراک‌گذاری", "📤 Share")
    val computedNote get() = t("هشدارها محاسبهٔ خود اپ‌اند و هشدار رسمی نیستند", "Alerts are computed by the app and are not official warnings")
    val loadFailed get() = t("دریافت داده ناموفق بود", "Couldn't load the weather")
    val retry get() = t("تلاش دوباره", "Retry")
    val undo get() = t("بازگرداندن", "Undo")
    val rename get() = t("تغییر نام", "Rename")
    val renameCity get() = t("نام جدید شهر", "New city name")
    val ok get() = t("تأیید", "OK")
    val cancel get() = t("انصراف", "Cancel")
    val recent get() = t("جستجوهای اخیر", "Recent searches")
    val swipeHint get() = t("برای رفتن بین شهرها بکش", "Swipe to switch cities")

    // location
    val locTitle get() = t("دسترسی به موقعیت تقریبی", "Approximate location")
    val locRationale get() = t(
        "فقط موقعیت تقریبی برای پیدا کردن هوای شهرت استفاده می‌شود. بدون آن هم می‌توانی شهر را دستی انتخاب کنی.",
        "Only your approximate location is used, to find the weather for your city. You can also pick a city manually.",
    )
    val locContinue get() = t("ادامه", "Continue")
    val locDenied get() = t("دسترسی موقعیت برای همیشه رد شده است. از تنظیمات گوشی فعالش کن.", "Location access is permanently denied. Enable it in system settings.")
    val locOff get() = t("موقعیت‌یاب گوشی خاموش است.", "Location is turned off on this device.")
    val openSettings get() = t("باز کردن تنظیمات", "Open settings")

    // settings
    val sCards get() = t("🧱 کارت‌های صفحهٔ اصلی", "🧱 Home screen cards")
    val sCardsReset get() = t("ترتیب پیش‌فرض", "Default order")
    val moveUp get() = t("بالا بردن", "Move up")
    val moveDown get() = t("پایین بردن", "Move down")
    val sMore get() = t("⚙️ بیشتر", "⚙️ More")
    val sThemeSystem get() = t("سیستم", "System")
    val sReduced get() = t("انیمیشن کم", "Reduced motion")
    val sReducedDesc get() = t("ذرات کمتر در صحنهٔ آسمان", "Fewer particles in the sky scene")
    val sEvening get() = t("خلاصهٔ فردا (عصرگاهی)", "Evening brief for tomorrow")
    val sEveningDesc get() = t("هر روز عصر وضعیت فردا را اعلان می‌کند", "A daily notification about tomorrow")
    val sEveningHour get() = t("ساعت خلاصهٔ فردا", "Evening brief hour")
    val sRefreshEvery get() = t("به‌روزرسانی ویجت‌ها هر", "Refresh widgets every")
    val sWifiOnly get() = t("به‌روزرسانی ویجت فقط با Wi-Fi", "Widget refresh on Wi-Fi only")
    val sWifiOnlyDesc get() = t("شبکهٔ بدون محدودیت حجم", "Unmetered networks only")
    val sBackup get() = t("پشتیبان تنظیمات و شهرها", "Back up settings and cities")
    val sExport get() = t("خروجی گرفتن", "Export")
    val sImport get() = t("بازیابی", "Import")
    val exported get() = t("فایل پشتیبان ذخیره شد", "Backup saved")
    val imported get() = t("تنظیمات و شهرها بازیابی شد", "Settings and cities restored")
    val backupFailed get() = t("فایل پشتیبان خوانده یا نوشته نشد", "Couldn't read or write the backup file")

    // notifications
    val chSevere get() = t("هشدارهای شدید", "Severe weather")
    val chRain get() = t("بارش", "Precipitation")
    val chAir get() = t("کیفیت هوا و گردوغبار", "Air quality and dust")
    val chUv get() = t("شاخص UV", "UV index")
    val appEstimate get() = t("محاسبهٔ اپ · غیررسمی", "App estimate · unofficial")
    fun tomorrowTitle(city: String) = t("فردا در $city", "Tomorrow in $city")


    // active alert banner (CUR-08)
    val alertBannerTitle get() = t("هشدار فعال", "Active alert")
    fun alertBannerMore(n: String) = t("و $n هشدار دیگر", "and $n more alerts")

    // first launch (BHV-01): never a blank screen, never an invented city
    val firstRunTitle get() = t("هوای کجا رو نشون بدم؟", "Whose weather should I show?")
    val firstRunBody get() = t(
        "یا موقعیت تقریبی‌ت رو پیدا می‌کنم، یا خودت شهر رو انتخاب کن. هر دو راه بعداً هم از صفحهٔ اصلی در دسترسن.",
        "I can find your approximate location, or you can pick a city yourself. Both stay available from the home screen later.",
    )
    val firstRunLocation get() = t("📍 پیدا کردن موقعیت من", "📍 Use my location")
    val firstRunSearch get() = t("🔎 انتخاب شهر", "🔎 Choose a city")
    val firstRunPopular get() = t("یا از شهرهای پرطرفدار انتخاب کن", "Or pick a popular city")
    val errorChooseCity get() = t("انتخاب شهر دیگر", "Choose another city")

    // city pager (CUR-12)
    fun pageIndicator(city: String, index: String, total: String) =
        t("$city، شهر $index از $total", "$city, city $index of $total")

    // default city (LOC-06)
    val defaultCity get() = t("پیش‌فرض", "Default")
    val setDefault get() = t("شهر پیش‌فرض شود", "Make default city")
    val unsetDefault get() = t("برداشتن از پیش‌فرض", "Remove as default")
    val defaultSet get() = t("شهر پیش‌فرض تنظیم شد", "Default city set")
    val defaultCleared get() = t("شهر پیش‌فرض برداشته شد", "Default city cleared")

    // about: attribution, licence, privacy summary (SET-10)
    val aboutAttribution get() = t(
        "داده‌های پیش‌بینی و جستجوی شهر از Open-Meteo و داده‌های کیفیت هوا از مدل CAMS اروپا (از طریق Open-Meteo) گرفته می‌شود.",
        "Forecast and city-search data come from Open-Meteo; air-quality data comes from Europe's CAMS model via Open-Meteo.",
    )
    val aboutLicence get() = t(
        "مجوز داده‌ها CC BY 4.0 است و نام منبع در همین صفحه آمده است؛ سرویس Open-Meteo برای استفادهٔ غیرتجاری رایگان است.",
        "The data is licensed CC BY 4.0 with attribution on this screen; the Open-Meteo service is free for non-commercial use.",
    )
    val aboutPrivacyExtra get() = t(
        "هیچ ردیاب یا تبلیغی در برنامه نیست و حسابی ساخته نمی‌شود. مختصات قبل از ارسال به دو رقم اعشار گرد می‌شود تا موقعیت دقیق فرستاده نشود.",
        "There are no trackers or ads and no account is created. Coordinates are rounded to 2 decimal places before sending, so an exact position never leaves the phone.",
    )

    // SET-04 calendar / digits
    val sCalendar get() = t("تقویم اصلی", "Primary calendar")
    val sCalendarJalali get() = t("شمسی", "Jalali (Solar Hijri)")
    val sCalendarGregorian get() = t("میلادی", "Gregorian")
    val sDigits get() = t("ارقام", "Digits")
    val sDigitsPersian get() = t("فارسی", "Persian")
    val sDigitsLatin get() = t("لاتین", "Latin")

    // DSG-08 explicit section states
    val dataUnavailable get() = t("دادهٔ این بخش در دسترس نیست", "Data for this section is unavailable")
    val searchTypeMore get() = t("برای جستجو دست‌کم دو حرف بنویس", "Type at least two letters to search")
    val searchOnlineUnavailable get() = t(
        "جستجوی آنلاین در دسترس نیست؛ نتایج آفلاین نشون داده می‌شن. اتصالت رو چک کن.",
        "Online search unavailable — showing offline results. Check your connection.",
    )
    val pageNoCache get() = t("برای این شهر هنوز داده‌ای ذخیره نشده و دریافتش هم ناموفق بود", "No saved data for this city yet, and loading it failed")
    val pageLoadCity get() = t("دریافت هوای این شهر", "Load this city's weather")

    // WDG-07 widget stale/offline
    fun wAge(age: String) = t("دادهٔ $age پیش", "Data from $age ago")
    val wOffline get() = t("آفلاین — آخرین دادهٔ ذخیره‌شده", "Offline — last saved data")

    fun cardName(card: HomeCard): String = when (card) {
        HomeCard.SCORE -> t("آسایش و دمای فعلی", "Comfort and current")
        HomeCard.SUMMARY -> t("خلاصهٔ امروز", "Today in short")
        HomeCard.STATS -> t("چهار شاخص سریع", "Quick stats")
        HomeCard.NOWCAST -> t("دو ساعت آینده", "Next 2 hours")
        HomeCard.WAVE -> t("منحنی دما", "Temperature curve")
        HomeCard.FEATURES -> t("لباس و بینش", "Clothing and insights")
        HomeCard.ALERTS -> t("هشدارها", "Alerts")
        HomeCard.HOURLY -> t("پیش‌بینی ساعتی", "Hourly")
        HomeCard.WIND -> t("قطب‌نمای باد", "Wind compass")
        HomeCard.ACTIVITIES -> t("فعالیت‌ها", "Activities")
        HomeCard.DETAILS -> t("جزئیات", "Details")
        HomeCard.ADVANCED -> t("بخش پیشرفته", "Advanced")
        HomeCard.AIR -> t("کیفیت هوا", "Air quality")
        HomeCard.SUN -> t("خورشید و ماه", "Sun and moon")
        HomeCard.DAILY -> t("پیش‌بینی ۱۶ روزه", "16-day forecast")
    }
}

fun xs(st: AppSettings): XStrings = XStrings(st.isFa, st.digits)
