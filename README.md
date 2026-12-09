# ফিরোজা দৈনিক চেকলিস্ট — Android অ্যাপ

ফিরোজা এন্টারপ্রাইজের অ্যাকাউন্টেন্ট, ম্যানেজার ও অডিটরের দৈনিক কাজের চেকলিস্টের Kotlin + Jetpack Compose Android অ্যাপ।

## বিল্ড ও রান

```bash
./gradlew assembleDebug
```

## কী কী আছে

| ট্যাব | কাজ |
|---|---|
| চেকলিস্ট | ভূমিকা বাছুন (অ্যাকাউন্টেন্ট / ম্যানেজার / অডিটর), তারিখ ও শপ বাছুন, **দৈনিক শতকরা (%) অগ্রগতি ট্র্যাকার**, কাজে টিক দিন, নোট লিখুন, নিজের কাজ যোগ করুন, গতকালের বাকি কাজ দেখুন ও সারসংক্ষেপ কপি করুন |
| ক্লোজিং | দৈনিক ক্লোজিং ফরম — মোট বিক্রি, আদায়, খরচ, হাতে ক্যাশ লিখলেই ক্যাশ অমিল অটো-হিসাব; ওপেনিং ক্যাশ, মোট আদায়, প্রত্যাশিত ক্যাশ ও অমিলের কারণসহ; **PDF ডাউনলোড ও শেয়ার**, হাতে আঁকা সই |
| সাপ্তাহিক | দিনের প্রবাহ, টিক দেওয়া যায় এমন সাপ্তাহিক/মাসিক কাজ (শতকরা অগ্রগতিসহ), লাল সংকেত (জানানো যায়), দায়িত্বের সারসংক্ষেপ, দৈনিক রিমাইন্ডার চালু/বন্ধ (সকাল ৯টা ও রাত ৮টা) |
| ইতিহাস | **আজকের মালিকের সারসংক্ষেপ** (সব শাখা এক নজরে, শাখা চাপলে চেকলিস্ট খোলে), গত ৭ দিনের শাখাভিত্তিক অগ্রগতি, প্রতিদিনের ক্যাশ অমিল, জানানো লাল সংকেত; প্রতিদিনের PDF, সব শাখার আজকের সারসংক্ষেপ কপি, **JSON ব্যাকআপ নেওয়া/ফেরানো** |

## প্রজেক্ট কাঠামো

```
app/src/main/java/com/example/
├── MainActivity.kt                  # নেভিগেশন (BottomBar / NavigationRail), তারিখ ও শাখা বাছাই
├── data/
│   ├── ChecklistData.kt             # ৯ শাখা, ৩৮ কাজ, ক্লোজিং ঘর, ম্যাট্রিক্স
│   ├── ChecklistStore.kt            # ডোমেইন মডেল, টাকার হিসাব ও ব্যাকআপ পার্সিং
│   ├── ChecklistRepository.kt       # Room + DataStore সমন্বিত অফলাইন-ফার্স্ট রিপোজিটরি
│   └── local/
│       ├── FirozaDatabase.kt        # Room ডাটাবেস, Entity ও Flow DAO
│       └── PreferencesDataStore.kt  # DataStore Preferences (শাখা, তারিখ, রিমাইন্ডার)
├── services/
│   ├── ReportPdfGenerator.kt        # PdfDocument দিয়ে বাংলা ফন্টসহ দৈনিক রিপোর্টের PDF তৈরি ও শেয়ার
│   └── ReminderScheduler.kt         # WorkManager দিয়ে সকাল ৯টা ও রাত ৮টার রিমাইন্ডার
└── ui/
    ├── ChecklistViewModel.kt        # স্টেট ম্যানেজমেন্ট (StateFlow)
    ├── components/
    │   ├── DailyProgressTrackerCard.kt # দৈনিক % অগ্রগতি রিং ও বার
    │   └── SignaturePadField.kt
    ├── screens/
    │   ├── ChecklistScreen.kt
    │   ├── ClosingScreen.kt
    │   ├── PeriodicScreen.kt
    │   └── HistoryScreen.kt
    └── theme/Theme.kt               # Material 3 থিম ও Hind Siliguri / IBM Plex Mono ফন্ট
```
