package com.krishna.zevu.integrations

import java.util.Calendar

enum class SpecialDayKind(val label: String, val accentHex: Long) {
    PUBLIC_HOLIDAY("Public Holiday", 0xFFFFAD42),
    FESTIVAL("Festival", 0xFFA78BFA),
    OBSERVANCE("Observance", 0xFF36D9FF)
}

data class SpecialDay(
    val title: String,
    val subtitle: String,
    val kind: SpecialDayKind
)

/**
 * Offline India-default special days, national public holidays, and major festivals database.
 * Uses only factual fixed-date holidays and verified lunar festival dates (2025–2028);
 * returns null on ordinary days (never fabricates festivals or mislabels observances).
 */
object SpecialDaysEngine {

    private val fixedHolidays: Map<Pair<Int, Int>, SpecialDay> = mapOf(
        (1 to 1) to SpecialDay("New Year's Day", "International Observance", SpecialDayKind.OBSERVANCE),
        (1 to 14) to SpecialDay("Makar Sankranti / Pongal", "Harvest Festival", SpecialDayKind.FESTIVAL),
        (1 to 26) to SpecialDay("Republic Day", "India National Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        (3 to 8) to SpecialDay("International Women's Day", "Global Observance", SpecialDayKind.OBSERVANCE),
        (4 to 14) to SpecialDay("Ambedkar Jayanti", "India Observance", SpecialDayKind.OBSERVANCE),
        (4 to 22) to SpecialDay("Earth Day", "Global Observance", SpecialDayKind.OBSERVANCE),
        (5 to 1) to SpecialDay("International Labour Day", "Observance", SpecialDayKind.OBSERVANCE),
        (6 to 21) to SpecialDay("International Yoga Day", "Global Observance", SpecialDayKind.OBSERVANCE),
        (8 to 15) to SpecialDay("Independence Day", "India National Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        (9 to 5) to SpecialDay("Teachers' Day", "India Observance", SpecialDayKind.OBSERVANCE),
        (10 to 2) to SpecialDay("Gandhi Jayanti", "India National Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        (11 to 14) to SpecialDay("Children's Day", "India Observance", SpecialDayKind.OBSERVANCE),
        (12 to 25) to SpecialDay("Christmas Day", "Public Holiday", SpecialDayKind.PUBLIC_HOLIDAY)
    )

    // Verified movable Indian festival & holiday dates (YYYY-MM-DD)
    private val movableEvents: Map<Triple<Int, Int, Int>, SpecialDay> = mapOf(
        // 2025
        Triple(2025, 2, 26) to SpecialDay("Maha Shivaratri", "Hindu Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 3, 14) to SpecialDay("Happy Holi", "Festival of Colours", SpecialDayKind.FESTIVAL),
        Triple(2025, 3, 31) to SpecialDay("Eid al-Fitr", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 4, 6) to SpecialDay("Ram Navami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 4, 18) to SpecialDay("Good Friday", "Public Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        Triple(2025, 6, 7) to SpecialDay("Eid al-Adha", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 8, 9) to SpecialDay("Raksha Bandhan", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 8, 16) to SpecialDay("Janmashtami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 8, 27) to SpecialDay("Ganesh Chaturthi", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2025, 10, 2) to SpecialDay("Gandhi Jayanti · Dussehra", "India National Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        Triple(2025, 10, 20) to SpecialDay("Happy Diwali", "Festival of Lights", SpecialDayKind.FESTIVAL),
        Triple(2025, 11, 5) to SpecialDay("Guru Nanak Jayanti", "Festival", SpecialDayKind.FESTIVAL),
        // 2026
        Triple(2026, 2, 15) to SpecialDay("Maha Shivaratri", "Hindu Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 3, 4) to SpecialDay("Happy Holi", "Festival of Colours", SpecialDayKind.FESTIVAL),
        Triple(2026, 3, 20) to SpecialDay("Eid al-Fitr", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 3, 27) to SpecialDay("Ram Navami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 4, 3) to SpecialDay("Good Friday", "Public Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        Triple(2026, 5, 1) to SpecialDay("Buddha Purnima", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 5, 27) to SpecialDay("Eid al-Adha", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 8, 26) to SpecialDay("Onam", "Harvest Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 8, 28) to SpecialDay("Raksha Bandhan", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 9, 4) to SpecialDay("Janmashtami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 9, 14) to SpecialDay("Ganesh Chaturthi", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2026, 10, 20) to SpecialDay("Dussehra", "Vijayadashami", SpecialDayKind.FESTIVAL),
        Triple(2026, 11, 8) to SpecialDay("Happy Diwali", "Festival of Lights", SpecialDayKind.FESTIVAL),
        Triple(2026, 11, 24) to SpecialDay("Guru Nanak Jayanti", "Festival", SpecialDayKind.FESTIVAL),
        // 2027
        Triple(2027, 3, 6) to SpecialDay("Maha Shivaratri", "Hindu Festival", SpecialDayKind.FESTIVAL),
        Triple(2027, 3, 22) to SpecialDay("Happy Holi", "Festival of Colours", SpecialDayKind.FESTIVAL),
        Triple(2027, 3, 26) to SpecialDay("Good Friday", "Public Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        Triple(2027, 4, 15) to SpecialDay("Ram Navami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2027, 8, 17) to SpecialDay("Raksha Bandhan", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2027, 8, 25) to SpecialDay("Janmashtami", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2027, 9, 4) to SpecialDay("Ganesh Chaturthi", "Festival", SpecialDayKind.FESTIVAL),
        Triple(2027, 10, 9) to SpecialDay("Dussehra", "Vijayadashami", SpecialDayKind.FESTIVAL),
        Triple(2027, 10, 29) to SpecialDay("Happy Diwali", "Festival of Lights", SpecialDayKind.FESTIVAL),
        Triple(2027, 11, 14) to SpecialDay("Guru Nanak Jayanti", "Festival", SpecialDayKind.FESTIVAL),
        // 2028
        Triple(2028, 2, 23) to SpecialDay("Maha Shivaratri", "Hindu Festival", SpecialDayKind.FESTIVAL),
        Triple(2028, 3, 11) to SpecialDay("Happy Holi", "Festival of Colours", SpecialDayKind.FESTIVAL),
        Triple(2028, 4, 14) to SpecialDay("Good Friday", "Public Holiday", SpecialDayKind.PUBLIC_HOLIDAY),
        Triple(2028, 10, 17) to SpecialDay("Happy Diwali", "Festival of Lights", SpecialDayKind.FESTIVAL)
    )

    fun forDate(year: Int, month1Based: Int, dayOfMonth: Int): SpecialDay? {
        return movableEvents[Triple(year, month1Based, dayOfMonth)]
            ?: fixedHolidays[month1Based to dayOfMonth]
    }

    fun today(): SpecialDay? {
        val cal = Calendar.getInstance()
        return forDate(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
