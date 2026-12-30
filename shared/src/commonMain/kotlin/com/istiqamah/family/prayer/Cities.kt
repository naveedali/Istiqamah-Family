package com.istiqamah.family.prayer

import com.batoulapps.adhan2.CalculationMethod

/**
 * Cities are picked by name so the app never needs location permission (Play Families policy).
 * Coordinates are city centres; that is accurate to a minute or two for prayer times.
 */
data class City(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val method: CalculationMethod,
    /** State, province or district, shown so that parents can tell places with the same name apart. */
    val region: String = "",
) {
    val label: String get() = "$name, $area"

    /** Everything after the name, such as "Illinois, United States". */
    val area: String get() = listOf(region, country).filter { it.isNotEmpty() }.joinToString()
}

/**
 * The short list shown before the parent types anything. Every other place comes from [CityDirectory].
 */
object Cities {
    private val mwl = CalculationMethod.MUSLIM_WORLD_LEAGUE
    private val isna = CalculationMethod.NORTH_AMERICA
    private val karachi = CalculationMethod.KARACHI
    private val egypt = CalculationMethod.EGYPTIAN
    private val uaq = CalculationMethod.UMM_AL_QURA
    private val dubai = CalculationMethod.DUBAI
    private val qatar = CalculationMethod.QATAR
    private val kuwait = CalculationMethod.KUWAIT
    private val sg = CalculationMethod.SINGAPORE
    private val turkey = CalculationMethod.TURKEY
    private val msc = CalculationMethod.MOON_SIGHTING_COMMITTEE

    val all: List<City> = listOf(
        City("London", "United Kingdom", 51.5074, -0.1278, "Europe/London", msc),
        City("Birmingham", "United Kingdom", 52.4862, -1.8904, "Europe/London", msc),
        City("Manchester", "United Kingdom", 53.4808, -2.2426, "Europe/London", msc),
        City("Bradford", "United Kingdom", 53.7960, -1.7594, "Europe/London", msc),
        City("Glasgow", "United Kingdom", 55.8642, -4.2518, "Europe/London", msc),
        City("Dublin", "Ireland", 53.3498, -6.2603, "Europe/Dublin", mwl),
        City("Paris", "France", 48.8566, 2.3522, "Europe/Paris", mwl),
        City("Berlin", "Germany", 52.5200, 13.4050, "Europe/Berlin", mwl),
        City("Amsterdam", "Netherlands", 52.3676, 4.9041, "Europe/Amsterdam", mwl),
        City("Brussels", "Belgium", 50.8503, 4.3517, "Europe/Brussels", mwl),
        City("Stockholm", "Sweden", 59.3293, 18.0686, "Europe/Stockholm", mwl),
        City("Oslo", "Norway", 59.9139, 10.7522, "Europe/Oslo", mwl),
        City("Copenhagen", "Denmark", 55.6761, 12.5683, "Europe/Copenhagen", mwl),
        City("Madrid", "Spain", 40.4168, -3.7038, "Europe/Madrid", mwl),
        City("Rome", "Italy", 41.9028, 12.4964, "Europe/Rome", mwl),
        City("Vienna", "Austria", 48.2082, 16.3738, "Europe/Vienna", mwl),
        City("Sarajevo", "Bosnia and Herzegovina", 43.8563, 18.4131, "Europe/Sarajevo", mwl),
        City("Istanbul", "Türkiye", 41.0082, 28.9784, "Europe/Istanbul", turkey),
        City("Ankara", "Türkiye", 39.9334, 32.8597, "Europe/Istanbul", turkey),
        City("Makkah", "Saudi Arabia", 21.3891, 39.8579, "Asia/Riyadh", uaq),
        City("Madinah", "Saudi Arabia", 24.5247, 39.5692, "Asia/Riyadh", uaq),
        City("Riyadh", "Saudi Arabia", 24.7136, 46.6753, "Asia/Riyadh", uaq),
        City("Jeddah", "Saudi Arabia", 21.4858, 39.1925, "Asia/Riyadh", uaq),
        City("Dubai", "United Arab Emirates", 25.2048, 55.2708, "Asia/Dubai", dubai),
        City("Abu Dhabi", "United Arab Emirates", 24.4539, 54.3773, "Asia/Dubai", dubai),
        City("Doha", "Qatar", 25.2854, 51.5310, "Asia/Qatar", qatar),
        City("Kuwait City", "Kuwait", 29.3759, 47.9774, "Asia/Kuwait", kuwait),
        City("Manama", "Bahrain", 26.2285, 50.5860, "Asia/Bahrain", uaq),
        City("Muscat", "Oman", 23.5880, 58.3829, "Asia/Muscat", mwl),
        City("Amman", "Jordan", 31.9454, 35.9284, "Asia/Amman", mwl),
        City("Jerusalem", "Palestine", 31.7683, 35.2137, "Asia/Jerusalem", mwl),
        City("Cairo", "Egypt", 30.0444, 31.2357, "Africa/Cairo", egypt),
        City("Casablanca", "Morocco", 33.5731, -7.5898, "Africa/Casablanca", mwl),
        City("Tunis", "Tunisia", 36.8065, 10.1815, "Africa/Tunis", mwl),
        City("Algiers", "Algeria", 36.7538, 3.0588, "Africa/Algiers", mwl),
        City("Lagos", "Nigeria", 6.5244, 3.3792, "Africa/Lagos", mwl),
        City("Nairobi", "Kenya", -1.2921, 36.8219, "Africa/Nairobi", mwl),
        City("Johannesburg", "South Africa", -26.2041, 28.0473, "Africa/Johannesburg", mwl),
        City("Cape Town", "South Africa", -33.9249, 18.4241, "Africa/Johannesburg", mwl),
        City("Karachi", "Pakistan", 24.8607, 67.0011, "Asia/Karachi", karachi),
        City("Lahore", "Pakistan", 31.5204, 74.3587, "Asia/Karachi", karachi),
        City("Islamabad", "Pakistan", 33.6844, 73.0479, "Asia/Karachi", karachi),
        City("Peshawar", "Pakistan", 34.0151, 71.5249, "Asia/Karachi", karachi),
        City("Delhi", "India", 28.7041, 77.1025, "Asia/Kolkata", karachi),
        City("Mumbai", "India", 19.0760, 72.8777, "Asia/Kolkata", karachi),
        City("Hyderabad", "India", 17.3850, 78.4867, "Asia/Kolkata", karachi),
        City("Dhaka", "Bangladesh", 23.8103, 90.4125, "Asia/Dhaka", karachi),
        City("Kuala Lumpur", "Malaysia", 3.1390, 101.6869, "Asia/Kuala_Lumpur", sg),
        City("Singapore", "Singapore", 1.3521, 103.8198, "Asia/Singapore", sg),
        City("Jakarta", "Indonesia", -6.2088, 106.8456, "Asia/Jakarta", sg),
        City("New York", "United States", 40.7128, -74.0060, "America/New_York", isna),
        City("Chicago", "United States", 41.8781, -87.6298, "America/Chicago", isna),
        City("Houston", "United States", 29.7604, -95.3698, "America/Chicago", isna),
        City("Los Angeles", "United States", 34.0522, -118.2437, "America/Los_Angeles", isna),
        City("Dearborn", "United States", 42.3223, -83.1763, "America/Detroit", isna),
        City("Toronto", "Canada", 43.6532, -79.3832, "America/Toronto", isna),
        City("Montreal", "Canada", 45.5019, -73.5674, "America/Toronto", isna),
        City("Vancouver", "Canada", 49.2827, -123.1207, "America/Vancouver", isna),
        City("Sydney", "Australia", -33.8688, 151.2093, "Australia/Sydney", mwl),
        City("Melbourne", "Australia", -37.8136, 144.9631, "Australia/Melbourne", mwl),
        City("Auckland", "New Zealand", -36.8485, 174.7633, "Pacific/Auckland", mwl),
    )

    /** The method most masjids in the country use, for places outside the short list. */
    fun methodFor(countryCode: String): CalculationMethod = when (countryCode) {
        "GB", "IM", "JE", "GG" -> msc
        "US", "CA", "PR", "VI" -> isna
        "PK", "IN", "BD", "AF" -> karachi
        "SA", "BH" -> uaq
        "EG" -> egypt
        "AE" -> dubai
        "QA" -> qatar
        "KW" -> kuwait
        "SG", "MY", "ID", "BN" -> sg
        "TR" -> turkey
        else -> mwl
    }
}
