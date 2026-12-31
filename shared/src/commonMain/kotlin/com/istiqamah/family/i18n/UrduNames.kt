package com.istiqamah.family.i18n

/** The 114 surahs in order, as they are written in Urdu. */
internal val urduSurahNames: List<String> = listOf(
    "الفاتحہ", "البقرہ", "آل عمران", "النساء", "المائدہ", "الانعام", "الاعراف", "الانفال",
    "التوبہ", "یونس", "ہود", "یوسف", "الرعد", "ابراہیم", "الحجر", "النحل", "بنی اسرائیل", "الکہف",
    "مریم", "طٰہٰ", "الانبیاء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل",
    "القصص", "العنکبوت", "الروم", "لقمان", "السجدہ", "الاحزاب", "سبا", "فاطر", "یٰسٓ",
    "الصافات", "صٓ", "الزمر", "المؤمن", "حٰمٓ السجدہ", "الشوریٰ", "الزخرف", "الدخان", "الجاثیہ",
    "الاحقاف", "محمد", "الفتح", "الحجرات", "قٓ", "الذاریات", "الطور", "النجم", "القمر",
    "الرحمٰن", "الواقعہ", "الحدید", "المجادلہ", "الحشر", "الممتحنہ", "الصف", "الجمعہ",
    "المنافقون", "التغابن", "الطلاق", "التحریم", "الملک", "القلم", "الحاقہ", "المعارج",
    "نوح", "الجن", "المزمل", "المدثر", "القیامہ", "الدہر", "المرسلات", "النبا",
    "النازعات", "عبس", "التکویر", "الانفطار", "المطففین", "الانشقاق", "البروج", "الطارق",
    "الاعلیٰ", "الغاشیہ", "الفجر", "البلد", "الشمس", "اللیل", "الضحیٰ", "الم نشرح", "التین",
    "العلق", "القدر", "البینہ", "الزلزال", "العادیات", "القارعہ", "التکاثر", "العصر",
    "الہمزہ", "الفیل", "قریش", "الماعون", "الکوثر", "الکافرون", "النصر", "اللہب",
    "الاخلاص", "الفلق", "الناس",
)

/** The short list of cities, their countries, and Pakistan's regions. Any other place keeps its own spelling. */
internal val urduPlaces: Map<String, String> = mapOf(
    "London" to "لندن", "Birmingham" to "برمنگھم", "Manchester" to "مانچسٹر", "Bradford" to "بریڈفورڈ", "Glasgow" to "گلاسگو",
    "Dublin" to "ڈبلن", "Paris" to "پیرس", "Berlin" to "برلن", "Amsterdam" to "ایمسٹرڈیم", "Brussels" to "برسلز",
    "Stockholm" to "اسٹاک ہوم", "Oslo" to "اوسلو", "Copenhagen" to "کوپن ہیگن", "Madrid" to "میڈرڈ", "Rome" to "روم",
    "Vienna" to "ویانا", "Sarajevo" to "سرائیوو", "Istanbul" to "استنبول", "Ankara" to "انقرہ", "Makkah" to "مکہ مکرمہ",
    "Madinah" to "مدینہ منورہ", "Riyadh" to "ریاض", "Jeddah" to "جدہ", "Dubai" to "دبئی", "Abu Dhabi" to "ابوظہبی",
    "Doha" to "دوحہ", "Kuwait City" to "کویت سٹی", "Manama" to "منامہ", "Muscat" to "مسقط", "Amman" to "عمان",
    "Jerusalem" to "یروشلم", "Cairo" to "قاہرہ", "Casablanca" to "کاسابلانکا", "Tunis" to "تیونس", "Algiers" to "الجزائر",
    "Lagos" to "لاگوس", "Nairobi" to "نیروبی", "Johannesburg" to "جوہانسبرگ", "Cape Town" to "کیپ ٹاؤن", "Karachi" to "کراچی",
    "Lahore" to "لاہور", "Islamabad" to "اسلام آباد", "Peshawar" to "پشاور", "Delhi" to "دہلی", "Mumbai" to "ممبئی",
    "Hyderabad" to "حیدرآباد", "Dhaka" to "ڈھاکا", "Kuala Lumpur" to "کوالالمپور", "Singapore" to "سنگاپور", "Jakarta" to "جکارتہ",
    "New York" to "نیویارک", "Chicago" to "شکاگو", "Houston" to "ہیوسٹن", "Los Angeles" to "لاس اینجلس", "Dearborn" to "ڈیئربورن",
    "Toronto" to "ٹورنٹو", "Montreal" to "مونٹریال", "Vancouver" to "وینکوور", "Sydney" to "سڈنی", "Melbourne" to "میلبورن",
    "Auckland" to "آکلینڈ",

    "United Kingdom" to "برطانیہ", "Ireland" to "آئرلینڈ", "France" to "فرانس", "Germany" to "جرمنی", "Netherlands" to "نیدرلینڈز",
    "Belgium" to "بیلجیم", "Sweden" to "سویڈن", "Norway" to "ناروے", "Denmark" to "ڈنمارک", "Spain" to "اسپین", "Italy" to "اٹلی",
    "Austria" to "آسٹریا", "Bosnia and Herzegovina" to "بوسنیا و ہرزیگووینا", "Türkiye" to "ترکیہ", "Saudi Arabia" to "سعودی عرب",
    "United Arab Emirates" to "متحدہ عرب امارات", "Qatar" to "قطر", "Kuwait" to "کویت", "Bahrain" to "بحرین", "Oman" to "عمان",
    "Jordan" to "اردن", "Palestine" to "فلسطین", "Egypt" to "مصر", "Morocco" to "مراکش", "Tunisia" to "تیونس", "Algeria" to "الجزائر",
    "Nigeria" to "نائجیریا", "Kenya" to "کینیا", "South Africa" to "جنوبی افریقہ", "Pakistan" to "پاکستان", "India" to "بھارت",
    "Bangladesh" to "بنگلہ دیش", "Malaysia" to "ملائیشیا", "Indonesia" to "انڈونیشیا", "United States" to "امریکہ",
    "Canada" to "کینیڈا", "Australia" to "آسٹریلیا", "New Zealand" to "نیوزی لینڈ", "Afghanistan" to "افغانستان", "Iran" to "ایران",
    "Iraq" to "عراق", "Syria" to "شام", "Lebanon" to "لبنان", "Yemen" to "یمن", "Sri Lanka" to "سری لنکا", "Nepal" to "نیپال",

    "Punjab" to "پنجاب", "Sindh" to "سندھ", "Khyber Pakhtunkhwa" to "خیبر پختونخوا", "Balochistan" to "بلوچستان",
    "Azad Kashmir" to "آزاد کشمیر", "Gilgit-Baltistan" to "گلگت بلتستان",
)
