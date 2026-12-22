package com.example.domain.logic

import com.example.core.localization.AppLanguage
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@JsonClass(generateAdapter = true)
data class QuizQuestion(
    val id: Int,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val category: String
)

@JsonClass(generateAdapter = true)
data class DailyQuizState(
    val uid: String = "",
    val dateKey: String = "",
    val answeredCount: Int = 0,
    val correctCount: Int = 0,
    val lockedWrong: Boolean = false,
    val rewardClaimed: Boolean = false,
    val lastAttemptAtMs: Long = 0L
)

object QuizBank {
    const val DAILY_QUESTION_LIMIT = 12
    const val DAILY_REWARD_BDT = 4.0
    private const val ANCHOR_DATE_KEY = "2026-11-27"
    private const val MS_PER_DAY = 86_400_000L

    private fun parseUtcEpochDay(dateKey: String): Long {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val millis = fmt.parse(dateKey)?.time ?: return 0L
            millis / MS_PER_DAY
        } catch (_: Exception) {
            0L
        }
    }

    /**
     * Unlocks 12 sequential questions per day identically for all users,
     * localized cleanly according to the selected AppLanguage.
     */
    fun dailyQuestionsForDate(
        dateKey: String,
        language: AppLanguage = AppLanguage.ENGLISH
    ): List<QuizQuestion> {
        val pool = if (language == AppLanguage.BANGLA) banglaQuestions else englishQuestions
        val anchorDay = parseUtcEpochDay(ANCHOR_DATE_KEY)
        val currentDay = parseUtcEpochDay(dateKey)
        val total = pool.size.coerceAtLeast(1)
        val offset = (((currentDay - anchorDay) * DAILY_QUESTION_LIMIT) % total + total).toInt() % total
        return (0 until DAILY_QUESTION_LIMIT.coerceAtMost(total)).map { idx ->
            pool[(offset + idx) % total]
        }
    }

    val banglaQuestions: List<QuizQuestion> = listOf(
        QuizQuestion(1, "বাংলাদেশের রাজধানী শহরের নাম কী?", listOf("চট্টগ্রাম", "ঢাকা", "সিলেট", "রাজশাহী"), 1, "বাংলাদেশ"),
        QuizQuestion(2, "বাংলাদেশের জাতীয় ফুল কোনটি?", listOf("গোলাপ", "শাপলা", "পদ্ম", "জবা"), 1, "বাংলাদেশ"),
        QuizQuestion(3, "বিশ্বের দীর্ঘতম প্রাকৃতিক সমুদ্রসৈকত কোনটি?", listOf("কুয়াকাটা", "কক্সবাজার", "সেন্টমার্টিন", "পতেঙ্গা"), 1, "বাংলাদেশ"),
        QuizQuestion(4, "বাংলাদেশের জাতীয় সংগীতের রচয়িতা কে?", listOf("কাজী নজরুল ইসলাম", "রবীন্দ্রনাথ ঠাকুর", "জসীমউদ্দীন", "সুকান্ত ভট্টাচার্য"), 1, "বাংলাদেশ"),
        QuizQuestion(5, "বাংলাদেশের জাতীয় পাখি কোনটি?", listOf("শালিক", "দোয়েল", "মাছরাঙা", "ময়না"), 1, "বাংলাদেশ"),
        QuizQuestion(6, "বাংলাদেশ কত সালে স্বাধীনতা অর্জন করে?", listOf("১৯৪৭", "১৯৫২", "১৯৭১", "১৯৭৫"), 2, "ইতিহাস"),
        QuizQuestion(7, "আন্তর্জাতিক মাতৃভাষা দিবস কবে পালিত হয়?", listOf("২৬ মার্চ", "২১ ফেব্রুয়ারি", "১৬ ডিসেম্বর", "১৪ এপ্রিল"), 1, "ইতিহাস"),
        QuizQuestion(8, "বাংলাদেশের দীর্ঘতম নদী কোনটি?", listOf("সুরমা", "মেঘনা", "বুড়িগঙ্গা", "গোমতী"), 1, "ভূগোল"),
        QuizQuestion(9, "সুন্দরবন বাংলাদেশের কোন বিভাগে প্রধানত অবস্থিত?", listOf("সিলেট", "খুলনা", "রংপুর", "ময়মনসিংহ"), 1, "ভূগোল"),
        QuizQuestion(10, "বাংলাদেশের মোট কয়টি বিভাগ রয়েছে?", listOf("৭টি", "৮টি", "৯টি", "১০টি"), 1, "বাংলাদেশ"),
        QuizQuestion(11, "পানির রাসায়নিক সংকেত কী?", listOf("O2", "H2O", "CO2", "NaCl"), 1, "বিজ্ঞান"),
        QuizQuestion(12, "সূর্যের সবচেয়ে কাছের গ্রহ কোনটি?", listOf("শুক্র", "বুধ", "মঙ্গল", "পৃথিবী"), 1, "বিজ্ঞান"),
        QuizQuestion(13, "মানবদেহে মোট কয়টি হাড় থাকে?", listOf("১৯৬টি", "২০৬টি", "২১৬টি", "২২৬টি"), 1, "বিজ্ঞান"),
        QuizQuestion(14, "কোন ভিটামিন সূর্যের আলো থেকে পাওয়া যায়?", listOf("ভিটামিন এ", "ভিটামিন সি", "ভিটামিন ডি", "ভিটামিন কে"), 2, "বিজ্ঞান"),
        QuizQuestion(15, "পৃথিবীর বায়ুমণ্ডলে সবচেয়ে বেশি কোন গ্যাস রয়েছে?", listOf("অক্সিজেন", "নাইট্রোজেন", "কার্বন ডাই অক্সাইড", "আর্গন"), 1, "বিজ্ঞান"),
        QuizQuestion(16, "সৌরজগতের সবচেয়ে বড় গ্রহ কোনটি?", listOf("শনি", "মঙ্গল", "বৃহস্পতি", "নেপচুন"), 2, "বিজ্ঞান"),
        QuizQuestion(17, "কোন গ্রহকে 'লাল গ্রহ' বলা হয়?", listOf("শুক্র", "মঙ্গল", "বুধ", "ইউরেনাস"), 1, "বিজ্ঞান"),
        QuizQuestion(18, "স্বাভাবিক চাপে পানি কত ডিগ্রি সেলসিয়াসে ফুটে?", listOf("৯০° সেলসিয়াস", "১০০° সেলসিয়াস", "১১০° সেলসিয়াস", "১২০° সেলসিয়াস"), 1, "বিজ্ঞান"),
        QuizQuestion(19, "মানবদেহের সবচেয়ে বড় অঙ্গ কোনটি?", listOf("ত্বক", "যকৃত", "মস্তিষ্ক", "হৃৎপিণ্ড"), 0, "বিজ্ঞান"),
        QuizQuestion(20, "প্রকৃতির সবচেয়ে কঠিন প্রাকৃতিক পদার্থ কোনটি?", listOf("সোনা", "লোহা", "হীরা", "রুপা"), 2, "বিজ্ঞান"),
        QuizQuestion(21, "CPU এর পূর্ণরূপ কী?", listOf("Central Processing Unit", "Computer Personal Unit", "Central Power Utility", "Core Program Unit"), 0, "প্রযুক্তি"),
        QuizQuestion(22, "১ বাইট সমান কত বিট?", listOf("৮ বিট", "৪ বিট", "১৬ বিট", "৩২ বিট"), 0, "প্রযুক্তি"),
        QuizQuestion(23, "ইন্টারনেটে নিরাপদ ওয়েব ঠিকানা কোন প্রোটোকল ব্যবহার করে?", listOf("HTTPS", "FTP", "SMTP", "POP3"), 0, "প্রযুক্তি"),
        QuizQuestion(24, "অ্যান্ড্রয়েড অ্যাপ প্যাকেজের ফাইল এক্সটেনশন কোনটি?", listOf(".exe", ".apk", ".pdf", ".mp3"), 1, "প্রযুক্তি"),
        QuizQuestion(25, "HTML মূলত কী তৈরিতে ব্যবহৃত হয়?", listOf("ওয়েব পেজের কাঠামো", "ভিডিও এডিটিং", "অডিও রেকর্ডিং", "প্রিন্টার ড্রাইভার"), 0, "প্রযুক্তি"),
        QuizQuestion(26, "RAM এর পূর্ণরূপ কী?", listOf("Read Access Memory", "Random Access Memory", "Run All Memory", "Rapid Action Memory"), 1, "প্রযুক্তি"),
        QuizQuestion(27, "১ কিলোবাইট সমান কত বাইট (বাইনারি)?", listOf("৫১২ বাইট", "১০০০ বাইট", "১০২৪ বাইট", "২০৪৮ বাইট"), 2, "প্রযুক্তি"),
        QuizQuestion(28, "কম্পিউটারে কপি করার কীবোর্ড শর্টকাট কোনটি?", listOf("Ctrl + V", "Ctrl + C", "Ctrl + X", "Ctrl + Z"), 1, "প্রযুক্তি"),
        QuizQuestion(29, "PDF এর পূর্ণরূপ কী?", listOf("Portable Document Format", "Public Data File", "Personal Digital Form", "Printed Document File"), 0, "প্রযুক্তি"),
        QuizQuestion(30, "গুগলের মূল কোম্পানির নাম কী?", listOf("Meta", "Microsoft", "Alphabet", "Apple"), 2, "প্রযুক্তি"),
        QuizQuestion(31, "পৃথিবীর বৃহত্তম মহাদেশ কোনটি?", listOf("আফ্রিকা", "ইউরোপ", "এশিয়া", "উত্তর আমেরিকা"), 2, "ভূগোল"),
        QuizQuestion(32, "বিশ্বের গভীরতম ও বৃহত্তম মহাসাগর কোনটি?", listOf("ভারত মহাসাগর", "প্রশান্ত মহাসাগর", "আটলান্টিক মহাসাগর", "সুমেরু মহাসাগর"), 1, "ভূগোল"),
        QuizQuestion(33, "পৃথিবীর সর্বোচ্চ পর্বতশৃঙ্গ কোনটি?", listOf("কাঞ্চনজঙ্ঘা", "মাউন্ট এভারেস্ট", "কে-টু", "তাজিংডং"), 1, "ভূগোল"),
        QuizQuestion(34, "মিশরের রাজধানী কোন শহর?", listOf("আলেকজান্দ্রিয়া", "কায়রো", "রিয়াদ", "দোহা"), 1, "ভূগোল"),
        QuizQuestion(35, "জাপানের মুদ্রার নাম কী?", listOf("ইউয়ান", "ইয়েন", "ওন", "ডলার"), 1, "সাধারণ জ্ঞান"),
        QuizQuestion(36, "একটি ত্রিভুজের তিন কোণের সমষ্টি কত ডিগ্রি?", listOf("৯০°", "১৮০°", "২৭০°", "৩৬০°"), 1, "গণিত"),
        QuizQuestion(37, "সর্বনিম্ন মৌলিক সংখ্যা কোনটি?", listOf("১", "২", "৩", "৫"), 1, "গণিত"),
        QuizQuestion(38, "১ ঘণ্টায় কত সেকেন্ড থাকে?", listOf("৩৬০০ সেকেন্ড", "১৮০০ সেকেন্ড", "৬০০ সেকেন্ড", "৭২০০ সেকেন্ড"), 0, "গণিত"),
        QuizQuestion(39, "১২ × ১২ সমান কত?", listOf("১২০", "১৪৪", "১৫৬", "১৬৮"), 1, "গণিত"),
        QuizQuestion(40, "একটি বৃত্তের পরিধি নির্ণয়ের সূত্র কোনটি?", listOf("πr²", "2πr", "4πr", "πd²"), 1, "গণিত"),
        QuizQuestion(41, "বাংলা সাহিত্যের বিদ্রোহী কবি কাকে বলা হয়?", listOf("কাজী নজরুল ইসলাম", "রবীন্দ্রনাথ ঠাকুর", "মাইকেল মধুসূদন দত্ত", "জীবনানন্দ দাশ"), 0, "সাহিত্য"),
        QuizQuestion(42, "বাংলাদেশের জাতীয় ফল কোনটি?", listOf("কাঁঠাল", "আম", "লিচু", "কলা"), 0, "বাংলাদেশ"),
        QuizQuestion(43, "বাংলাদেশের জাতীয় মাছ কোনটি?", listOf("ইলিশ", "রুই", "কাতলা", "পাঙ্গাশ"), 0, "বাংলাদেশ"),
        QuizQuestion(44, "পদ্মা সেতুর দৈর্ঘ্য কত কিলোমিটার?", listOf("৬.১৫ কিমি", "৪.৮ কিমি", "৫.৫ কিমি", "৭.২ কিমি"), 0, "বাংলাদেশ"),
        QuizQuestion(45, "জাতীয় স্মৃতিসৌধ কোথায় অবস্থিত?", listOf("সাভার", "গাজীপুর", "নারায়ণগঞ্জ", "কুমিল্লা"), 0, "বাংলাদেশ"),
        QuizQuestion(46, "একটি ক্রিকেট দলের মাঠে মোট কতজন খেলোয়াড় খেলে?", listOf("৯ জন", "১১ জন", "১০ জন", "১২ জন"), 1, "খেলাধুলা"),
        QuizQuestion(47, "অলিম্পিক পতাকায় কয়টি বৃত্ত থাকে?", listOf("৫টি", "৪টি", "৬টি", "৭টি"), 0, "খেলাধুলা"),
        QuizQuestion(48, "বাংলাদেশের মুদ্রার নাম কী?", listOf("রুপি", "টাকা", "দিনার", "রিয়াল"), 1, "সাধারণ জ্ঞান"),
        QuizQuestion(49, "উদ্ভিদ সালোকসংশ্লেষণ প্রক্রিয়ায় কোন গ্যাস গ্রহণ করে?", listOf("কার্বন ডাই অক্সাইড", "অক্সিজেন", "হাইড্রোজেন", "নাইট্রোজেন"), 0, "বিজ্ঞান"),
        QuizQuestion(50, "১ বছরে সাধারণত কত দিন থাকে?", listOf("৩৬৫ দিন", "৩৬০ দিন", "৩৫৫ দিন", "৩৬৮ দিন"), 0, "সাধারণ জ্ঞান")
    )

    val englishQuestions: List<QuizQuestion> = listOf(
        QuizQuestion(1, "What is the capital city of Bangladesh?", listOf("Chattogram", "Dhaka", "Sylhet", "Rajshahi"), 1, "Bangladesh"),
        QuizQuestion(2, "Which flower is the national flower of Bangladesh?", listOf("Rose", "Water Lily (Shapla)", "Lotus", "Hibiscus"), 1, "Bangladesh"),
        QuizQuestion(3, "Which is the longest natural sea beach in the world?", listOf("Kuakata", "Cox's Bazar", "Saint Martin", "Patenga"), 1, "Bangladesh"),
        QuizQuestion(4, "Who wrote the national anthem of Bangladesh?", listOf("Kazi Nazrul Islam", "Rabindranath Tagore", "Jasimuddin", "Sukanta Bhattacharya"), 1, "Bangladesh"),
        QuizQuestion(5, "What is the national bird of Bangladesh?", listOf("Myna", "Oriental Magpie-Robin (Doyel)", "Kingfisher", "Parrot"), 1, "Bangladesh"),
        QuizQuestion(6, "In which year did Bangladesh gain independence?", listOf("1947", "1952", "1971", "1975"), 2, "History"),
        QuizQuestion(7, "When is International Mother Language Day observed?", listOf("26 March", "21 February", "16 December", "14 April"), 1, "History"),
        QuizQuestion(8, "Which is the longest river in Bangladesh?", listOf("Surma", "Meghna", "Buriganga", "Gomti"), 1, "Geography"),
        QuizQuestion(9, "In which division of Bangladesh is the Sundarbans mainly located?", listOf("Sylhet", "Khulna", "Rangpur", "Mymensingh"), 1, "Geography"),
        QuizQuestion(10, "How many administrative divisions does Bangladesh have?", listOf("7", "8", "9", "10"), 1, "Bangladesh"),
        QuizQuestion(11, "What is the chemical formula of water?", listOf("O2", "H2O", "CO2", "NaCl"), 1, "Science"),
        QuizQuestion(12, "Which planet is closest to the Sun?", listOf("Venus", "Mercury", "Mars", "Earth"), 1, "Science"),
        QuizQuestion(13, "How many bones are in the adult human body?", listOf("196", "206", "216", "226"), 1, "Science"),
        QuizQuestion(14, "Which vitamin is mainly produced from sunlight exposure?", listOf("Vitamin A", "Vitamin C", "Vitamin D", "Vitamin K"), 2, "Science"),
        QuizQuestion(15, "Which gas is most abundant in Earth's atmosphere?", listOf("Oxygen", "Nitrogen", "Carbon Dioxide", "Argon"), 1, "Science"),
        QuizQuestion(16, "Which is the largest planet in our solar system?", listOf("Saturn", "Mars", "Jupiter", "Neptune"), 2, "Science"),
        QuizQuestion(17, "Which planet is known as the 'Red Planet'?", listOf("Venus", "Mars", "Mercury", "Uranus"), 1, "Science"),
        QuizQuestion(18, "At what temperature does water boil at standard sea-level pressure?", listOf("90°C", "100°C", "110°C", "120°C"), 1, "Science"),
        QuizQuestion(19, "Which is the largest organ of the human body?", listOf("Skin", "Liver", "Brain", "Heart"), 0, "Science"),
        QuizQuestion(20, "What is the hardest naturally occurring substance?", listOf("Gold", "Iron", "Diamond", "Silver"), 2, "Science"),
        QuizQuestion(21, "What does CPU stand for?", listOf("Central Processing Unit", "Computer Personal Unit", "Central Power Utility", "Core Program Unit"), 0, "Technology"),
        QuizQuestion(22, "How many bits make 1 byte?", listOf("8 bits", "4 bits", "16 bits", "32 bits"), 0, "Technology"),
        QuizQuestion(23, "Which protocol secures encrypted web browsing?", listOf("HTTPS", "FTP", "SMTP", "POP3"), 0, "Technology"),
        QuizQuestion(24, "What is the standard file extension of an Android app package?", listOf(".exe", ".apk", ".pdf", ".mp3"), 1, "Technology"),
        QuizQuestion(25, "What is HTML primarily used to build?", listOf("Web page structure", "Video editing", "Audio mixing", "Printer drivers"), 0, "Technology"),
        QuizQuestion(26, "What does RAM stand for?", listOf("Read Access Memory", "Random Access Memory", "Run All Memory", "Rapid Action Memory"), 1, "Technology"),
        QuizQuestion(27, "How many bytes equal 1 binary kilobyte (KiB)?", listOf("512 bytes", "1000 bytes", "1024 bytes", "2048 bytes"), 2, "Technology"),
        QuizQuestion(28, "Which keyboard shortcut copies selected text on a PC?", listOf("Ctrl + V", "Ctrl + C", "Ctrl + X", "Ctrl + Z"), 1, "Technology"),
        QuizQuestion(29, "What does PDF stand for?", listOf("Portable Document Format", "Public Data File", "Personal Digital Form", "Printed Document File"), 0, "Technology"),
        QuizQuestion(30, "What is the parent company of Google?", listOf("Meta", "Microsoft", "Alphabet", "Apple"), 2, "Technology"),
        QuizQuestion(31, "Which is the largest continent on Earth?", listOf("Africa", "Europe", "Asia", "North America"), 2, "Geography"),
        QuizQuestion(32, "Which is the largest and deepest ocean in the world?", listOf("Indian Ocean", "Pacific Ocean", "Atlantic Ocean", "Arctic Ocean"), 1, "Geography"),
        QuizQuestion(33, "What is the highest mountain peak in the world?", listOf("Kanchenjunga", "Mount Everest", "K2", "Tajingdong"), 1, "Geography"),
        QuizQuestion(34, "Which city is the capital of Egypt?", listOf("Alexandria", "Cairo", "Riyadh", "Doha"), 1, "Geography"),
        QuizQuestion(35, "What is the official currency of Japan?", listOf("Yuan", "Yen", "Won", "Dollar"), 1, "General Knowledge"),
        QuizQuestion(36, "What is the sum of interior angles of a triangle?", listOf("90°", "180°", "270°", "360°"), 1, "Math"),
        QuizQuestion(37, "Which is the smallest prime number?", listOf("1", "2", "3", "5"), 1, "Math"),
        QuizQuestion(38, "How many seconds are there in 1 hour?", listOf("3,600 seconds", "1,800 seconds", "600 seconds", "7,200 seconds"), 0, "Math"),
        QuizQuestion(39, "What is 12 multiplied by 12?", listOf("120", "144", "156", "168"), 1, "Math"),
        QuizQuestion(40, "Which formula gives the circumference of a circle?", listOf("πr²", "2πr", "4πr", "πd²"), 1, "Math"),
        QuizQuestion(41, "Who is celebrated as the Rebel Poet of Bengali literature?", listOf("Kazi Nazrul Islam", "Rabindranath Tagore", "Michael Madhusudan Dutt", "Jibanananda Das"), 0, "Literature"),
        QuizQuestion(42, "What is the national fruit of Bangladesh?", listOf("Jackfruit", "Mango", "Lychee", "Banana"), 0, "Bangladesh"),
        QuizQuestion(43, "What is the national fish of Bangladesh?", listOf("Hilsa (Ilish)", "Rui", "Katla", "Pangash"), 0, "Bangladesh"),
        QuizQuestion(44, "What is the total length of the Padma Bridge?", listOf("6.15 km", "4.80 km", "5.50 km", "7.20 km"), 0, "Bangladesh"),
        QuizQuestion(45, "Where is the National Martyrs' Memorial of Bangladesh located?", listOf("Savar", "Gazipur", "Narayanganj", "Comilla"), 0, "Bangladesh"),
        QuizQuestion(46, "How many players represent one cricket team on the field?", listOf("9 players", "11 players", "10 players", "12 players"), 1, "Sports"),
        QuizQuestion(47, "How many interlocking rings appear on the Olympic flag?", listOf("5 rings", "4 rings", "6 rings", "7 rings"), 0, "Sports"),
        QuizQuestion(48, "What is the currency of Bangladesh?", listOf("Rupee", "Taka (BDT)", "Dinar", "Rial"), 1, "General Knowledge"),
        QuizQuestion(49, "Which gas do plants absorb during photosynthesis?", listOf("Carbon Dioxide", "Oxygen", "Hydrogen", "Nitrogen"), 0, "Science"),
        QuizQuestion(50, "How many days are in a standard non-leap year?", listOf("365 days", "360 days", "355 days", "368 days"), 0, "General Knowledge")
    )

    val questions: List<QuizQuestion> get() = englishQuestions
}
